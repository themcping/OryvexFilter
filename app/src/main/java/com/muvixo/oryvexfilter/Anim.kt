package com.muvixo.oryvexfilter

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator

/** Smooth 60/120fps native motion engine for Oryvex Filter. */
object Anim {
    /** Material 3 Expressive / iOS-style emphasized ease-out cubic bezier. */
    val EASE_OUT = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)

    /** Smooth deceleration for exit transitions. */
    val EASE_IN = AccelerateInterpolator(1.6f)

    /** Tactile spring overshoot for micro-interactions. */
    val SPRING = OvershootInterpolator(1.45f)

    private fun enabled(): Boolean = ValueAnimator.areAnimatorsEnabled()

    /** Attaches subtle spring press-scale feedback to any interactive view without blocking clicks. */
    @SuppressLint("ClickableViewAccessibility")
    fun pressScale(v: View, scaleDown: Float = 0.96f) {
        v.setOnTouchListener { view, event ->
            if (!enabled()) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.animate().cancel()
                    view.animate()
                        .scaleX(scaleDown)
                        .scaleY(scaleDown)
                        .setDuration(85)
                        .setInterpolator(EASE_OUT)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.animate().cancel()
                    view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(240)
                        .setInterpolator(SPRING)
                        .start()
                }
            }
            false
        }
    }

    /** Staggers child views smoothly upward with fade-in on tab switch. */
    fun staggerEnter(container: ViewGroup, dpUnit: Float) {
        if (!enabled()) return
        val maxAnimated = minOf(container.childCount, 9)
        for (i in 0 until maxAnimated) {
            val child = container.getChildAt(i)
            child.alpha = 0f
            child.translationY = dpUnit * 18f
            child.scaleX = 0.985f
            child.scaleY = 0.985f
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(i * 30L)
                .setDuration(320L)
                .setInterpolator(EASE_OUT)
                .start()
        }
    }

    /** Subtle pop-in animation for active navigation pill or status badge. */
    fun popIn(v: View) {
        if (!enabled()) return
        v.scaleX = 0.86f
        v.scaleY = 0.86f
        v.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(240L)
            .setInterpolator(SPRING)
            .start()
    }

    /** Smoothly animates a floating bottom sheet panel sliding up and backdrop dimming in. */
    fun sheetEnter(backdrop: View, panel: View, dpUnit: Float) {
        if (!enabled()) return
        backdrop.alpha = 0f
        backdrop.animate()
            .alpha(1f)
            .setDuration(220L)
            .setInterpolator(EASE_OUT)
            .start()

        panel.translationY = dpUnit * 200f
        panel.alpha = 0.1f
        panel.scaleX = 0.96f
        panel.scaleY = 0.96f
        panel.animate()
            .translationY(0f)
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(330L)
            .setInterpolator(EASE_OUT)
            .start()
    }

    /** Smoothly slides down a floating bottom sheet and fades backdrop before dismissing. */
    fun sheetDismiss(backdrop: View, panel: View, dpUnit: Float, onDone: () -> Unit) {
        if (!enabled()) {
            onDone()
            return
        }
        backdrop.animate()
            .alpha(0f)
            .setDuration(190L)
            .setInterpolator(EASE_IN)
            .start()

        panel.animate()
            .translationY(dpUnit * 190f)
            .alpha(0f)
            .scaleX(0.97f)
            .setDuration(200L)
            .setInterpolator(EASE_IN)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    onDone()
                }
            })
            .start()
    }

    /** Smooth expand/collapse with alpha reveal and optional chevron flip. */
    fun toggleExpand(target: View, chevron: View? = null) {
        val opening = target.visibility != View.VISIBLE
        chevron?.animate()
            ?.rotation(if (opening) 180f else 0f)
            ?.setDuration(220L)
            ?.setInterpolator(EASE_OUT)
            ?.start()

        if (!enabled()) {
            target.visibility = if (opening) View.VISIBLE else View.GONE
            return
        }

        if (opening) {
            target.visibility = View.VISIBLE
            target.alpha = 0f
            target.translationY = -12f
            target.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(240L)
                .setInterpolator(EASE_OUT)
                .setListener(null)
                .start()
        } else {
            target.animate()
                .alpha(0f)
                .translationY(-8f)
                .setDuration(160L)
                .setInterpolator(EASE_IN)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        target.visibility = View.GONE
                        target.alpha = 1f
                        target.translationY = 0f
                    }
                })
                .start()
        }
    }

    /** Floating top toast banner slide-in and auto-dismiss. */
    fun bannerShow(banner: View, dpUnit: Float, onDone: () -> Unit) {
        if (!enabled()) {
            banner.postDelayed(onDone, 2200L)
            return
        }
        banner.alpha = 0f
        banner.translationY = -dpUnit * 32f
        banner.scaleX = 0.94f
        banner.animate()
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .setDuration(260L)
            .setInterpolator(SPRING)
            .start()

        banner.postDelayed({
            banner.animate()
                .alpha(0f)
                .translationY(-dpUnit * 24f)
                .setDuration(200L)
                .setInterpolator(EASE_IN)
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        onDone()
                    }
                })
                .start()
        }, 2300L)
    }

    /** Soft breathing pulse animation for live probing indicators. */
    fun pulse(v: View): ObjectAnimator? {
        if (!enabled()) return null
        return ObjectAnimator.ofPropertyValuesHolder(
            v,
            PropertyValuesHolder.ofFloat(View.ALPHA, 1f, 0.45f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.08f, 1f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.08f, 1f)
        ).apply {
            duration = 1400L
            repeatCount = ValueAnimator.INFINITE
            interpolator = EASE_OUT
            start()
        }
    }
}
