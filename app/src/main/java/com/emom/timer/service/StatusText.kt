package com.emom.timer.service

import android.content.res.Resources
import com.emom.timer.R
import com.emom.timer.domain.Phase
import com.emom.timer.domain.Status
import com.emom.timer.domain.TimerMode
import com.emom.timer.domain.WorkoutState

/** What the timer is doing, such as "Round 3/12 · Paused". The notification and the list share it. */
fun WorkoutState.statusText(resources: Resources, nowMs: Long): String {
    val config = timeline.config
    val segment = positionAt(nowMs).segment
    val isRestTimer = config.mode == TimerMode.REST
    val count =
        if (isRestTimer) resources.getString(R.string.sets_count, setsDone)
        else resources.getString(R.string.round_of, segment.round, config.rounds)
    val doing = when (status) {
        Status.READY -> R.string.ready
        Status.PAUSED -> R.string.paused
        Status.FINISHED -> if (isRestTimer) R.string.rest_over else R.string.finished
        Status.RUNNING -> when (segment.phase) {
            Phase.PREPARE -> R.string.phase_prepare
            Phase.WORK -> R.string.phase_work
            Phase.REST -> R.string.phase_rest
        }
    }
    return "$count · ${resources.getString(doing)}"
}
