package com.rexx.agent.feature.activation

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.rexx.agent.core.model.AssistantState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-accelerated ~64dp (~1.0 cm) 3D glass-sphere orb view used by both
 * [FloatingButtonService] and [RexxVoiceInteractionSession].
 *
 * Shows all 6 [AssistantState]s with live voice-amplitude waves in LISTENING,
 * radiating reply pulse waves in SPEAKING, a 3D specular highlight, Fresnel glass rim,
 * and a springy 3D pop-in animation when invoked over any app.
 */
class FloatingOrbView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var currentState: AssistantState = AssistantState.IDLE
    private var targetAmplitude: Float = 0f
    private var smoothedAmplitude: Float = 0f
    private var phase: Float = 0f
    private var followUpActive: Boolean = false

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcRect = RectF()
    private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var lastW = 0
    private var lastH = 0
    private var idleGradient: Shader? = null
    private var activeGradient: Shader? = null
    private var specularGradient: Shader? = null
    private var shadowGradient: Shader? = null
    private var thinkingSweep: Shader? = null

    private val animator: ValueAnimator = ValueAnimator.ofFloat(0f, (2f * PI).toFloat()).apply {
        duration = 2_000L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { va ->
            phase = va.animatedValue as Float
            // Smooth amplitude so voice waves feel fluid and alive.
            val lerp = if (targetAmplitude > smoothedAmplitude) 0.35f else 0.16f
            smoothedAmplitude += (targetAmplitude - smoothedAmplitude) * lerp
            if (isAttachedToWindow && visibility == VISIBLE) {
                invalidate()
            }
        }
    }

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        cameraDistance = 8_000f * resources.displayMetrics.density
    }

    /**
     * Plays a tactile 3D pop-in spring animation (scale + perspective X-tilt + elevation)
     * whenever "Hey Rex" or the assistant gesture invokes the ~1 cm floating orb.
     */
    fun playPopIn3D() {
        animate().cancel()
        alpha = 0f
        scaleX = 0.32f
        scaleY = 0.32f
        rotationX = 28f
        translationZ = 0f
        animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .rotationX(0f)
            .translationZ(18f * resources.displayMetrics.density)
            .setDuration(420L)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.85f))
            .start()
    }

    fun applySnapshot(snapshot: FloatingOrbSnapshot) {
        val stateChanged = snapshot.assistantState != currentState
        currentState = snapshot.assistantState
        targetAmplitude = snapshot.amplitude.coerceIn(0f, 1f)
        followUpActive = snapshot.followUpActive
        if (stateChanged) {
            rebuildShaders(width, height)
            updateAnimatorForState()
        }
        if (isAttachedToWindow) invalidate()
    }

    private fun updateAnimatorForState() {
        animator.duration = when (currentState) {
            AssistantState.IDLE -> 3_400L
            AssistantState.LISTENING -> 1_100L
            AssistantState.THINKING -> 1_300L
            AssistantState.SPEAKING -> 1_250L
            AssistantState.SUCCESS -> 1_800L
            AssistantState.ERROR -> 900L
        }
        if (isAttachedToWindow && !animator.isRunning) {
            animator.start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateAnimatorForState()
        playPopIn3D()
    }

    override fun onDetachedFromWindow() {
        animate().cancel()
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShaders(w, h)
    }

    private fun rebuildShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        lastW = w
        lastH = h
        val cx = w / 2f
        val cy = h / 2f
        val radius = minOf(w, h) * 0.36f

        idleGradient = RadialGradient(
            cx - radius * 0.25f,
            cy - radius * 0.25f,
            radius * 1.35f,
            intArrayOf(
                Color.parseColor("#FF1C2B54"),
                Color.parseColor("#FF0B0E1D"),
                Color.parseColor("#FF030305")
            ),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )

        val primaryColor = when (currentState) {
            AssistantState.IDLE -> Color.parseColor("#FF4F7CFF")
            AssistantState.LISTENING -> Color.parseColor("#FF22D3EE")
            AssistantState.THINKING -> Color.parseColor("#FFA855F7")
            AssistantState.SPEAKING -> Color.parseColor("#FF7DD3FC")
            AssistantState.SUCCESS -> Color.parseColor("#FF34D399")
            AssistantState.ERROR -> Color.parseColor("#FFFB7185")
        }
        val innerColor = when (currentState) {
            AssistantState.THINKING -> Color.parseColor("#FF2D1247")
            AssistantState.LISTENING -> Color.parseColor("#FF062C38")
            AssistantState.SPEAKING -> Color.parseColor("#FF1D1B4B")
            AssistantState.SUCCESS -> Color.parseColor("#FF062C22")
            AssistantState.ERROR -> Color.parseColor("#FF3A0C18")
            else -> Color.parseColor("#FF1A1740")
        }

        activeGradient = RadialGradient(
            cx - radius * 0.22f,
            cy - radius * 0.22f,
            radius * 1.3f,
            intArrayOf(primaryColor, innerColor, Color.parseColor("#FF030305")),
            floatArrayOf(0f, 0.50f, 1f),
            Shader.TileMode.CLAMP
        )

        specularGradient = RadialGradient(
            cx - radius * 0.34f,
            cy - radius * 0.38f,
            radius * 0.62f,
            intArrayOf(
                Color.argb(175, 255, 255, 255),
                Color.argb(65, 214, 238, 255),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )

        shadowGradient = RadialGradient(
            cx,
            cy + radius * 0.92f,
            radius * 0.85f,
            intArrayOf(
                Color.argb(110, 0, 0, 0),
                Color.argb(40, 0, 0, 0),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )

        thinkingSweep = SweepGradient(
            cx,
            cy,
            intArrayOf(
                Color.TRANSPARENT,
                Color.parseColor("#FFA855F7"),
                Color.parseColor("#FFEC4899"),
                Color.parseColor("#FF60A5FA"),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.28f, 0.52f, 0.76f, 1f)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        if (lastW != width || lastH != height) rebuildShaders(width, height)

        val density = resources.displayMetrics.density
        val cx = w / 2f
        val cy = h / 2f
        val minDim = minOf(w, h)
        val baseRadius = minDim * 0.33f
        val breathe = sin(phase.toDouble()).toFloat()

        // Slight horizontal shake during ERROR.
        val shakeX = if (currentState == AssistantState.ERROR) {
            sin((phase * 4f).toDouble()).toFloat() * 3f * density
        } else 0f

        canvas.save()
        canvas.translate(shakeX, 0f)

        // 1. Outer state-specific waves / rings
        when (currentState) {
            AssistantState.IDLE -> {
                val pulseR = baseRadius * (1.06f + 0.04f * breathe)
                wavePaint.shader = null
                wavePaint.color = Color.argb((72 + 34 * breathe).toInt(), 79, 124, 255)
                wavePaint.strokeWidth = 2f * density
                canvas.drawCircle(cx, cy, pulseR, wavePaint)
            }
            AssistantState.LISTENING -> {
                val amp = smoothedAmplitude.coerceIn(0.08f, 1f)
                // Two expanding live amplitude wave rings
                for (i in 0..1) {
                    val ringProgress = ((phase / (2f * PI.toFloat())) + i * 0.5f) % 1f
                    val ringR = baseRadius * (1.0f + ringProgress * (0.30f + amp * 0.24f))
                    val alpha = ((1f - ringProgress) * (145 + 95 * amp)).toInt().coerceIn(0, 255)
                    wavePaint.shader = null
                    wavePaint.color = Color.argb(alpha, 34, 211, 238)
                    wavePaint.strokeWidth = (2.4f + amp * 2.2f) * density
                    canvas.drawCircle(cx, cy, ringR, wavePaint)
                }
            }
            AssistantState.THINKING -> {
                val ringR = baseRadius * 1.18f
                arcRect.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR)
                val deg = Math.toDegrees(phase.toDouble()).toFloat()
                canvas.save()
                canvas.rotate(deg, cx, cy)
                rimPaint.shader = thinkingSweep
                rimPaint.strokeWidth = 3.5f * density
                canvas.drawArc(arcRect, 0f, 360f, false, rimPaint)
                canvas.restore()
            }
            AssistantState.SPEAKING -> {
                for (i in 0..2) {
                    val p = ((phase / (2f * PI.toFloat())) + i * 0.33f) % 1f
                    val r = baseRadius * (1.02f + p * 0.36f)
                    val a = ((1f - p) * 160).toInt().coerceIn(0, 255)
                    wavePaint.shader = null
                    wavePaint.color = Color.argb(a, 125, 211, 252)
                    wavePaint.strokeWidth = 2.2f * density
                    canvas.drawCircle(cx, cy, r, wavePaint)
                }
            }
            AssistantState.SUCCESS -> {
                val glowR = baseRadius * (1.14f + 0.05f * breathe)
                wavePaint.shader = null
                wavePaint.color = Color.argb(180, 52, 211, 153)
                wavePaint.strokeWidth = 3f * density
                canvas.drawCircle(cx, cy, glowR, wavePaint)
            }
            AssistantState.ERROR -> {
                val errR = baseRadius * (1.12f + 0.06f * breathe)
                wavePaint.shader = null
                wavePaint.color = Color.argb(200, 251, 113, 133)
                wavePaint.strokeWidth = 3.2f * density
                canvas.drawCircle(cx, cy, errR, wavePaint)
            }
        }

        // 2. Soft 3D drop shadow beneath the floating sphere
        shadowPaint.shader = shadowGradient
        canvas.drawCircle(cx, cy + baseRadius * 0.20f, baseRadius * 1.15f, shadowPaint)

        // 3. Obsidian 3D sphere body
        val coreScale = when (currentState) {
            AssistantState.LISTENING -> 1f + smoothedAmplitude * 0.08f
            AssistantState.SPEAKING -> 1f + 0.04f * breathe
            else -> 1f
        }
        val bodyRadius = baseRadius * coreScale
        corePaint.shader = if (currentState == AssistantState.IDLE) idleGradient else activeGradient
        canvas.drawCircle(cx, cy, bodyRadius, corePaint)

        // 4. 3D glass specular highlight (upper-left key light)
        specularPaint.shader = specularGradient
        canvas.drawCircle(cx, cy, bodyRadius * 0.96f, specularPaint)

        // 5. Fresnel rim highlight
        rimPaint.shader = null
        rimPaint.strokeWidth = 2f * density
        rimPaint.color = when (currentState) {
            AssistantState.IDLE -> if (followUpActive) Color.parseColor("#FF22D3EE") else Color.parseColor("#CC8B5CF6")
            AssistantState.LISTENING -> Color.parseColor("#FF22D3EE")
            AssistantState.THINKING -> Color.parseColor("#FFC084FC")
            AssistantState.SPEAKING -> Color.parseColor("#FF7DD3FC")
            AssistantState.SUCCESS -> Color.parseColor("#FF34D399")
            AssistantState.ERROR -> Color.parseColor("#FFFB7185")
        }
        canvas.drawCircle(cx, cy, bodyRadius, rimPaint)

        // 6. Center waveform bars / state icon inside the orb
        drawCenterGlyph(canvas, cx, cy, bodyRadius, density)

        canvas.restore()
    }

    private fun drawCenterGlyph(canvas: Canvas, cx: Float, cy: Float, bodyR: Float, density: Float) {
        when (currentState) {
            AssistantState.LISTENING -> {
                val amp = smoothedAmplitude.coerceIn(0.12f, 1f)
                barPaint.color = Color.WHITE
                barPaint.strokeWidth = 3f * density
                val spacing = bodyR * 0.24f
                for (i in -2..2) {
                    val x = cx + i * spacing
                    val waveMod = (0.55f + 0.45f * sin((phase * 2.5f + i * 1.1f).toDouble()).toFloat())
                    val centerWeight = 1f - kotlin.math.abs(i) * 0.18f
                    val halfH = bodyR * (0.12f + 0.40f * amp * waveMod * centerWeight)
                    canvas.drawLine(x, cy - halfH, x, cy + halfH, barPaint)
                }
            }
            AssistantState.SPEAKING -> {
                barPaint.color = Color.WHITE
                barPaint.strokeWidth = 3f * density
                val spacing = bodyR * 0.26f
                for (i in -1..1) {
                    val x = cx + i * spacing
                    val waveMod = 0.5f + 0.5f * cos((phase * 2f + i * 1.3f).toDouble()).toFloat()
                    val halfH = bodyR * (0.16f + 0.28f * waveMod)
                    canvas.drawLine(x, cy - halfH, x, cy + halfH, barPaint)
                }
            }
            AssistantState.THINKING -> {
                centerDotPaint.color = Color.parseColor("#FFD6EEFF")
                val dotR = 3.2f * density
                for (i in -1..1) {
                    val bounce = sin((phase * 2f + i * 0.9f).toDouble()).toFloat() * 3.5f * density
                    canvas.drawCircle(cx + i * bodyR * 0.30f, cy + bounce, dotR, centerDotPaint)
                }
            }
            AssistantState.SUCCESS -> {
                barPaint.color = Color.WHITE
                barPaint.strokeWidth = 3.2f * density
                val s = bodyR * 0.30f
                canvas.drawLine(cx - s * 0.7f, cy + s * 0.05f, cx - s * 0.12f, cy + s * 0.65f, barPaint)
                canvas.drawLine(cx - s * 0.12f, cy + s * 0.65f, cx + s * 0.85f, cy - s * 0.55f, barPaint)
            }
            AssistantState.ERROR -> {
                barPaint.color = Color.WHITE
                barPaint.strokeWidth = 3.2f * density
                val s = bodyR * 0.26f
                canvas.drawLine(cx - s, cy - s, cx + s, cy + s, barPaint)
                canvas.drawLine(cx - s, cy + s, cx + s, cy - s, barPaint)
            }
            AssistantState.IDLE -> {
                // Crisp minimal orange/white mic capsule
                barPaint.color = Color.WHITE
                barPaint.strokeWidth = 2.8f * density
                val micW = bodyR * 0.18f
                val micH = bodyR * 0.28f
                canvas.drawRoundRect(
                    cx - micW, cy - micH * 1.15f,
                    cx + micW, cy + micH * 0.35f,
                    micW, micW, barPaint
                )
                arcRect.set(cx - micW * 1.9f, cy - micH * 0.45f, cx + micW * 1.9f, cy + micH * 0.95f)
                canvas.drawArc(arcRect, 0f, 180f, false, barPaint)
                canvas.drawLine(cx, cy + micH * 0.95f, cx, cy + micH * 1.45f, barPaint)
            }
        }
    }
}
