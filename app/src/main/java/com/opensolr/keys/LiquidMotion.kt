package com.opensolr.keys

import android.animation.ValueAnimator
import android.app.Activity
import android.view.MotionEvent
import android.view.View

object LiquidMotion {
    fun bindHome(activity: Activity) {
        val cards = intArrayOf(
            R.id.card_emojis,
            R.id.card_appearance,
            R.id.card_keyboards,
            R.id.card_typing,
            R.id.card_backup,
            R.id.card_about
        )

        for (id in cards) {
            val view = activity.findViewById<View>(id)

            view.setOnTouchListener { v, event ->
                if (!ValueAnimator.areAnimatorsEnabled()) {
                    return@setOnTouchListener false
                }

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> animate(v, 0.975f, 110)
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL -> animate(v, 1f, 180)
                }

                false
            }
        }
    }

    private fun animate(view: View, scale: Float, duration: Long) {
        view.animate()
            .cancel()

        view.animate()
            .scaleX(scale)
            .scaleY(scale)
            .setDuration(duration)
            .start()
    }
}
