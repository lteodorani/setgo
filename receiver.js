'use strict';

// The phone owns all workout logic and sends a full snapshot on every change and every few
// seconds. This page only advances the last snapshot with its own clock and draws it.

const NAMESPACE = 'urn:x-cast:com.emom.timer';
const $ = (id) => document.getElementById(id);

let snapshot = null;
let receivedAt = 0;

function receive(message) {
  const now = performance.now();
  // Small differences are network delay. Following them would make the clock stutter.
  const drift = snapshot ? message.elapsedMs - elapsedAt(now) : Infinity;
  const sameRun = snapshot && snapshot.status === 'RUNNING' && message.status === 'RUNNING' &&
    snapshot.name === message.name && snapshot.totalMs === message.totalMs;
  const elapsedMs = sameRun && Math.abs(drift) < 250 ? elapsedAt(now) : message.elapsedMs;
  snapshot = { ...message, elapsedMs };
  receivedAt = now;
  layout();
  draw();
}

function elapsedAt(now) {
  const running = snapshot.status === 'RUNNING' ? now - receivedAt : 0;
  return Math.min(snapshot.elapsedMs + running, snapshot.totalMs);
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

  const count = s.barStyle === 'SEGMENTED' ? s.rounds : 1;
  const bar = $('bar');
  if (bar.childElementCount !== count) {
    bar.replaceChildren(...Array.from({ length: count }, () => {
      const cell = document.createElement('div');
      cell.append(document.createElement('i'));
      return cell;
    }));
    bar.style.gap = `${Math.min(0.6, 22 / count)}vw`;
    bar.classList.toggle('many', count > 30);
  }
}

function setText(id, text) {
  if ($(id).textContent !== text) $(id).textContent = text;
}

function draw() {
  const s = snapshot;
  const elapsed = elapsedAt(performance.now());
  const phase = s.phases.find((p) => elapsed < p.startMs + p.durationMs) ?? s.phases[s.phases.length - 1];
  const progress = (elapsed - phase.startMs) / phase.durationMs;
  const resting = phase.phase === 'REST';

  const labels = { READY: 'Ready', PAUSED: 'Paused', FINISHED: 'Finished!' };
  const phases = { PREPARE: 'Get ready', WORK: 'Work', REST: 'Rest' };
  setText('phase', labels[s.status] ?? phases[phase.phase]);
  setText('clock', formatSeconds(Math.ceil((phase.startMs + phase.durationMs - elapsed) / 1000)));
  setText('round', `${phase.round}/${s.rounds}`);
  setText('elapsed', formatSeconds(Math.floor(Math.max(0, elapsed) / 1000)));
  setText('note', resting ? '' : s.notes[phase.round - 1] ?? '');

  const root = $('workout').classList;
  root.toggle('ring', s.barStyle === 'RING');
  root.toggle('rest', phase.phase !== 'WORK' && s.status === 'RUNNING');
  root.toggle('paused', s.status === 'PAUSED');

  if (s.barStyle === 'RING') {
    document.querySelector('#ring .fill').style.strokeDasharray = `${progress} 1`;
  } else if (s.barStyle === 'SEGMENTED') {
    const starts = s.phases.filter((p) => p.phase === 'WORK').map((p) => p.startMs);
    [...$('bar').children].forEach((cell, i) => {
      const end = starts[i + 1] ?? s.totalMs;
      const fraction = Math.max(0, Math.min(1, (elapsed - starts[i]) / (end - starts[i])));
      cell.firstChild.style.transform = `scaleX(${fraction})`;
    });
  } else {
    $('bar').firstChild.firstChild.style.transform = `scaleX(${progress})`;
  }
}

function tick() {
  if (snapshot?.status === 'RUNNING') draw();
  requestAnimationFrame(tick);
}
requestAnimationFrame(tick);

/**
 * Preview without a TV: index.html?demo, with optional parameters
 * style=linear|segmented|ring, status=running|paused|ready|finished, t=<elapsed ms, from -10000>, rounds, rest.
 */
function demo(params) {
  const rounds = Number(params.get('rounds') ?? 5);
  const restMs = Number(params.get('rest') ?? 1) * 60000;
  const phases = [{ phase: 'PREPARE', round: 1, startMs: -10000, durationMs: 10000 }];
  let startMs = 0;
  for (let round = 1; round <= rounds; round++) {
    phases.push({ phase: 'WORK', round, startMs, durationMs: 60000 });
    startMs += 60000;
    if (restMs > 0 && round < rounds) {
      phases.push({ phase: 'REST', round, startMs, durationMs: restMs });
      startMs += restMs;
    }
  }
  receive({
    name: 'Demo workout',
    status: (params.get('status') ?? 'running').toUpperCase(),
    elapsedMs: Number(params.get('t') ?? 0),
    totalMs: startMs,
    rounds,
    phases,
    notes: Array(rounds).fill('10 burpees + 15 squats'),
    barStyle: (params.get('style') ?? 'linear').toUpperCase(),
    colors: { background: '#000000', text: '#FFFFFF', accent: '#C6FF00' },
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
