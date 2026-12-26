'use strict';

// The phone owns all workout logic and sends a full snapshot on every change and every few
// seconds. This page only advances the last snapshot with its own clock and draws it.

const NAMESPACE = 'urn:x-cast:com.emom.timer';
const $ = (id) => document.getElementById(id);

let snapshot = null;
let receivedAt = 0;

function receive(message) {
  if (message.status === 'IDLE') {
    snapshot = null;
    $('waiting').hidden = false;
    $('workout').hidden = true;
    return;
  }
  const now = performance.now();
  // Small differences are network delay. Following them would make the clock stutter.
  const sameRun = snapshot && snapshot.status === 'RUNNING' && message.status === 'RUNNING' &&
    snapshot.name === message.name && snapshot.totalMs === message.totalMs;
  const drift = sameRun
    ? (message.elapsedMs - message.leadInMs) - (elapsedAt(now) - leadInAt(now)) : Infinity;
  const { elapsedMs, leadInMs } = Math.abs(drift) < 250
    ? { elapsedMs: elapsedAt(now), leadInMs: leadInAt(now) } : message;
  snapshot = { ...message, elapsedMs, leadInMs };
  receivedAt = now;
  layout();
  draw();
}

function sinceReceived(now) {
  return snapshot.status === 'RUNNING' ? now - receivedAt : 0;
}

/** What is left of the countdown to get ready. Workout time stands still until it is over. */
function leadInAt(now) {
  return Math.max(0, snapshot.leadInMs - sinceReceived(now));
}

function elapsedAt(now) {
  const counted = Math.max(0, sinceReceived(now) - snapshot.leadInMs);
  return Math.min(snapshot.elapsedMs + counted, snapshot.totalMs);
}

function formatSeconds(seconds) {
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`;
}

/** Sets up everything that only changes with a new snapshot. */
function layout() {
  const s = snapshot;
  $('waiting').hidden = true;
  $('workout').hidden = false;
  for (const [key, value] of Object.entries(s.colors)) {
    if (/^#[0-9a-f]{6}$/i.test(value)) document.documentElement.style.setProperty(`--${key}`, value);
  }
  // Not color-mix(): older Cast devices run browsers without it.
  if (/^#[0-9a-f]{6}$/i.test(s.colors.text)) {
    const [r, g, b] = [1, 3, 5].map((i) => parseInt(s.colors.text.slice(i, i + 2), 16));
    document.documentElement.style.setProperty('--track', `rgba(${r}, ${g}, ${b}, 0.16)`);
  }
  $('name').textContent = s.name;
  $('total').textContent = `${Math.round(s.totalMs / 60000)} min`;

  // A rest timer is a single countdown: it counts sets, and has no total worth showing.
  $('count').textContent = s.mode === 'REST' ? 'Sets done' : 'Round';
  document.querySelectorAll('.emom').forEach((item) => { item.hidden = s.mode === 'REST'; });

  const count = s.barStyle.startsWith('SEGMENTED') ? s.rounds : 1;
  const bar = $('bar');
  if (bar.dataset.style !== s.barStyle || bar.childElementCount !== count) {
    bar.dataset.style = s.barStyle;
    bar.replaceChildren(...Array.from({ length: count }, () => {
      const cell = document.createElement('div');
      cell.append(document.createElement('i'));
      return cell;
    }));
    bar.style.gap = `${Math.min(0.6, 22 / count)}vw`;
    bar.classList.toggle('many', count > 30);

    const { slot, gap } = ringSlots();
    $('ring').replaceChildren(...['track', 'fill'].flatMap((kind) =>
      Array.from({ length: count }, (_, i) => {
        const arc = document.createElementNS('http://www.w3.org/2000/svg', 'circle');
        const attributes = { class: kind, cx: 50, cy: 50, r: 47, pathLength: 360,
          transform: `rotate(${-90 + i * slot + gap / 2} 50 50)` };
        for (const [key, value] of Object.entries(attributes)) arc.setAttribute(key, value);
        arc.style.strokeDasharray = `${slot - gap} 360`;
        return arc;
      })));
  }
}

/** Degrees per ring segment, and the gap between segments. The plain ring is one closed slot. */
function ringSlots() {
  if (snapshot.barStyle !== 'SEGMENTED_RING') return { slot: 360, gap: 0 };
  const slot = 360 / snapshot.rounds;
  return { slot, gap: Math.min(4, slot * 0.25) };
}

function setText(id, text) {
  if ($(id).textContent !== text) $(id).textContent = text;
}

function draw() {
  const s = snapshot;
  const now = performance.now();
  const elapsed = elapsedAt(now);
  const leadIn = leadInAt(now);
  const phase = s.phases.find((p) => elapsed < p.startMs + p.durationMs) ?? s.phases[s.phases.length - 1];
  const kind = leadIn > 0 ? 'PREPARE' : phase.phase;
  const remaining = leadIn > 0 ? leadIn : phase.startMs + phase.durationMs - elapsed;
  const progress = 1 - remaining / (leadIn > 0 ? s.leadInTotalMs : phase.durationMs);

  const statuses = { READY: 'Ready', PAUSED: 'Paused', FINISHED: s.mode === 'REST' ? 'Rest over' : 'Finished!' };
  const phases = { PREPARE: 'Get ready', WORK: 'Work', REST: 'Rest' };
  setText('phase', statuses[s.status] ?? phases[kind]);
  setText('clock', formatSeconds(Math.ceil(remaining / 1000)));
  setText('round', s.mode === 'REST' ? `${s.setsDone}` : `${phase.round}/${s.rounds}`);
  setText('elapsed', formatSeconds(Math.floor(elapsed / 1000)));
  setText('note', phase.phase === 'REST' ? '' : s.notes[phase.round - 1] ?? '');

  const root = $('workout').classList;
  root.toggle('ring', s.barStyle.endsWith('RING'));
  root.toggle('prepare', kind === 'PREPARE');
  root.toggle('rest', kind === 'REST');
  root.toggle('paused', s.status === 'PAUSED');

  let fractions = [progress];
  if (s.barStyle.startsWith('SEGMENTED')) {
    const starts = s.phases.filter((p) => p.phase === 'WORK').map((p) => p.startMs);
    fractions = starts.map((start, i) => {
      const end = starts[i + 1] ?? s.totalMs;
      return Math.max(0, Math.min(1, (elapsed - start) / (end - start)));
    });
  }
  if (s.barStyle.endsWith('RING')) {
    const { slot, gap } = ringSlots();
    document.querySelectorAll('#ring .fill').forEach((arc, i) => {
      arc.style.strokeDasharray = `${(slot - gap) * fractions[i]} 360`;
    });
  } else {
    [...$('bar').children].forEach((cell, i) => {
      cell.firstChild.style.transform = `scaleX(${fractions[i]})`;
    });
  }
}

function tick() {
  if (snapshot?.status === 'RUNNING') draw();
  requestAnimationFrame(tick);
}
requestAnimationFrame(tick);

/**
 * Preview without a TV: index.html?demo, with optional parameters
 * style=linear|segmented|ring|segmented_ring, status=running|paused|ready|finished, t=<elapsed ms>, lead=<countdown ms left>, rounds, rest.
 * mode=rest previews a rest timer of rest minutes.
 */
function demo(params) {
  const rounds = Number(params.get('rounds') ?? 5);
  const restMs = Number(params.get('rest') ?? 1) * 60000;
  const phases = [];
  let startMs = 0;
  const mode = (params.get('mode') ?? 'emom').toUpperCase();
  if (mode === 'REST') {
    phases.push({ phase: 'REST', round: 1, startMs, durationMs: restMs });
    startMs = restMs;
  }
  for (let round = 1; mode === 'EMOM' && round <= rounds; round++) {
    phases.push({ phase: 'WORK', round, startMs, durationMs: 60000 });
    startMs += 60000;
    if (restMs > 0 && round < rounds) {
      phases.push({ phase: 'REST', round, startMs, durationMs: restMs });
      startMs += restMs;
    }
  }
  receive({
    name: 'Demo workout',
    mode,
    status: (params.get('status') ?? 'running').toUpperCase(),
    elapsedMs: Number(params.get('t') ?? 0),
    leadInMs: Number(params.get('lead') ?? 0),
    leadInTotalMs: 10000,
    totalMs: startMs,
    rounds,
    setsDone: 3,
    phases,
    notes: Array(rounds).fill('10 burpees + 15 squats'),
    barStyle: (params.get('style') ?? 'ring').toUpperCase(),
    colors: { background: '#000000', text: '#FFFFFF', accent: '#C6FF00', prepare: '#40C4FF' },
  });
}

const params = new URLSearchParams(location.search);
if (params.has('demo')) {
  demo(params);
} else {
  const context = cast.framework.CastReceiverContext.getInstance();
  context.addCustomMessageListener(NAMESPACE, (event) => receive(event.data));
  const options = new cast.framework.CastReceiverOptions();
  options.customNamespaces = { [NAMESPACE]: cast.framework.system.MessageType.JSON };
  // No media ever plays here, so the default idle timeout would close the page mid-workout.
  options.disableIdleTimeout = true;
  context.start(options);
}
