package com.selios.reend.foundation.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Modo de repetición de un keyframe ReEnd.
 *
 * - [Once]: animación finita (entradas, salidas, micro-feedback).
 * - [Infinite]: loop que reinicia suavemente (`RepeatMode.Restart`).
 * - [Alternate]: loop de ida y vuelta (`RepeatMode.Reverse`).
 */
enum class ReEndMotionRepeat { Once, Infinite, Alternate }

/**
 * Catálogo de los **25 keyframes** documentados en `ai/09-animation.md` §4.
 *
 * Cada entrada conserva la duración y el easing normativos del CSS (o del
 * preset Tailwind cuando el keyframe solo existe allí). Es la fuente de
 * verdad que consume [ReEndMotionSpecs] y la que se usa en los tests de
 * contrato.
 *
 * Notas de fidelidad:
 * - [Glitch] usa interpolación lineal en Compose (el CSS omite el timing y
 *   usa `ease`); el port nativo (`ReEndGlitchText`) interpola linealmente.
 * - [CursorBlink] no usa un easing continuo: se implementa con `keyframes`
 *   para reproducir el `step-end` del CSS.
 * - [AccordionDown]/[AccordionUp] usan las curvas específicas del sistema,
 *   no los tokens generales.
 */
enum class ReEndKeyframe(
    /** Duración normativa en milisegundos. */
    val durationMillis: Int,
    /** Curva normativa. */
    val easing: Easing,
    /** Repetición del keyframe. */
    val repeat: ReEndMotionRepeat = ReEndMotionRepeat.Once,
    /** `animation-fill-mode: forwards` (solo relevante en animaciones finitas). */
    val fillForwards: Boolean = true,
) {
    FadeIn(300, ReEndEasing.cssEase),
    FadeOut(200, ReEndEasing.sharp),
    FadeInUp(400, ReEndEasing.default),
    FadeInDown(400, ReEndEasing.default),
    SlideInRight(400, ReEndEasing.default),
    ScaleIn(300, ReEndEasing.default),
    Rotate(1000, LinearEasing, ReEndMotionRepeat.Infinite, fillForwards = false),
    LoadingDot(1400, ReEndEasing.inOut, ReEndMotionRepeat.Infinite, fillForwards = false),
    Glitch(3000, LinearEasing, ReEndMotionRepeat.Infinite, fillForwards = false),
    CursorBlink(1000, LinearEasing, ReEndMotionRepeat.Infinite, fillForwards = false),
    PulseGlow(2000, ReEndEasing.inOut, ReEndMotionRepeat.Infinite, fillForwards = false),
    SkeletonShimmer(1500, ReEndEasing.cssEase, ReEndMotionRepeat.Infinite, fillForwards = false),
    SlideDown(300, ReEndEasing.cssEase),
    DiamondSpin(800, LinearEasing, ReEndMotionRepeat.Infinite, fillForwards = false),
    SwitchThumbSpin(350, ReEndEasing.bounce),
    Shrink(5000, LinearEasing),
    CountUp(400, ReEndEasing.default),
    DialogIn(300, ReEndEasing.cssEase),
    AccordionDown(250, ReEndEasing.accordionDown),
    AccordionUp(200, ReEndEasing.accordionUp),
    Shake(400, ReEndEasing.sharp),
    SlideUp(300, ReEndEasing.sharp),
    ParticleDrift(3000, ReEndEasing.inOut, ReEndMotionRepeat.Infinite, fillForwards = false),
    ScanLine(2000, LinearEasing, ReEndMotionRepeat.Infinite, fillForwards = false),
    FrequencyBar(800, ReEndEasing.inOut, ReEndMotionRepeat.Alternate, fillForwards = false),
}

/**
 * Specs reutilizables para el catálogo de motion ReEnd.
 *
 * Todas las funciones devuelven [AnimationSpec] listas para
 * `animateFloatAsState`, `updateTransition`, `AnimatedVisibility`, etc.
 * Las animaciones **finitas** respetan `reduceMotion` devolviendo `snap()`;
 * los **loops** también devuelven `snap()` para no iniciar bucles cuando la
 * accesibilidad los desactiva (preferible a un loop a duración ~0).
 *
 * El parámetro `reduceMotion` no se lee del tema dentro de estas funciones
 * puras para poder testearlas sin composición. En UI se pasa
 * `ReEndTheme.reduceMotion`:
 *
 * ```kotlin
 * val alpha by animateFloatAsState(
 *     targetValue = if (visible) 1f else 0f,
 *     animationSpec = ReEndMotionSpecs.fadeIn(ReEndTheme.reduceMotion),
 *     label = "fade-in",
 * )
 * ```
 *
 * Geometría:
 * - `fadeInUp` / `fadeInDown`: 16 dp.
 * - `slideInRight`: -24 dp (entra desde la izquierda; nombre histórico).
 * - `countUp`: 8 dp.
 * - `scaleIn`: 0.92 → 1.
 * - `dialogIn`: 0.96 → 1 (sin el translate de centrado web).
 * - `shake`: ±4 dp.
 * - `particleDrift`: ±3 dp.
 */
object ReEndMotionSpecs {

    /** Los 25 keyframes del catálogo, en el orden de `09-animation.md` §4.1. */
    val catalog: List<ReEndKeyframe> = ReEndKeyframe.entries

    // ── Geometría documentada ────────────────────────────────────────────────
    val fadeInUpOffsetY: Dp = 16.dp
    val fadeInDownOffsetY: Dp = (-16).dp
    val slideInRightOffsetX: Dp = (-24).dp
    val countUpOffsetY: Dp = 8.dp
    const val scaleInInitialScale: Float = 0.92f
    const val dialogInitialScale: Float = 0.96f
    val shakeAmplitude: Dp = 4.dp
    val particleDriftAmplitude: Dp = 3.dp

    // ── Duraciones de loops fuera de escala (`09-animation.md` §2.3) ────────
    const val particleSlowMillis: Int = 4500
    const val particleMediumMillis: Int = 3500
    const val particleFastMillis: Int = 2500
    const val frequencyBarSlowMillis: Int = 1400
    const val frequencyBarMediumMillis: Int = 800
    const val frequencyBarFastMillis: Int = 400

    // ── Entradas / salidas finitas ───────────────────────────────────────────
    /**
     * Transición finita genérica para cambios de estado que no tienen un
     * keyframe propio (color de hover, elevación, opacidad de un chip…).
     *
     * Usa [ReEndDuration] / [ReEndEasing] y devuelve `snap()` con
     * `reduceMotion`, igual que el resto del catálogo. Es el equivalente
     * nativo de `transition-colors duration-* ease-*`:
     *
     * ```kotlin
     * animateColorAsState(
     *     targetValue = target,
     *     animationSpec = ReEndMotionSpecs.transition(
     *         reduceMotion = ReEndTheme.reduceMotion,
     *         durationMillis = ReEndDuration.fast,
     *         easing = ReEndEasing.sharp,
     *     ),
     * )
     * ```
     */
    fun <T> transition(
        reduceMotion: Boolean = false,
        durationMillis: Int = ReEndDuration.normal,
        easing: Easing = ReEndEasing.default,
    ): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else tween(durationMillis = durationMillis, easing = easing)

    fun <T> fadeIn(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.FadeIn, reduceMotion)

    fun <T> fadeOut(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.FadeOut, reduceMotion)

    /** Entrada por scroll por defecto: opacidad + 16 dp desde abajo. */
    fun <T> fadeInUp(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.FadeInUp, reduceMotion)

    /** Entrada desde arriba: opacidad + 16 dp descendiendo. */
    fun <T> fadeInDown(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.FadeInDown, reduceMotion)

    /** Entrada lateral; el nombre histórico dice "Right" pero entra desde la izquierda (-24 dp). */
    fun <T> slideInRight(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.SlideInRight, reduceMotion)

    /** Escala 0.92 → 1 + opacidad. */
    fun <T> scaleIn(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.ScaleIn, reduceMotion)

    /** Expansión vertical con origen superior (`scaleY 0 → 1`). */
    fun <T> slideDown(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.SlideDown, reduceMotion)

    /** Entrada desde abajo (bottom sheet, toast): `translateY(100% → 0)` + opacidad. */
    fun <T> slideUp(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.SlideUp, reduceMotion)

    /** Giro único del thumb de switch, con overshoot (`bounce`). */
    fun <T> switchThumbSpin(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.SwitchThumbSpin, reduceMotion)

    /** Temporizador visual del toast: `scaleX 1 → 0`, 5 s lineales. */
    fun <T> shrink(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.Shrink, reduceMotion)

    /** Entrada de métricas: opacidad + 8 dp desde abajo. */
    fun <T> countUp(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.CountUp, reduceMotion)

    /** Apertura de diálogo: opacidad + 0.96 → 1 (el diálogo ya está centrado). */
    fun <T> dialogIn(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.DialogIn, reduceMotion)

    /** Expansión de acordeón (medir contenido con `animateContentSize`). */
    fun <T> accordionDown(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.AccordionDown, reduceMotion)

    /** Colapso de acordeón. */
    fun <T> accordionUp(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        finite(ReEndKeyframe.AccordionUp, reduceMotion)

    // ── Loops decorativos ────────────────────────────────────────────────────
    /** Rotación genérica 0 → 360°, 1 s lineal. */
    fun rotate(
        reduceMotion: Boolean = false,
        durationMillis: Int = ReEndKeyframe.Rotate.durationMillis,
    ): AnimationSpec<Float> =
        loop(ReEndKeyframe.Rotate, reduceMotion, durationMillis = durationMillis)

    /** Dot de carga: opacidad 0.2 → 1 → 0.2 y escala 0.8 → 1 → 0.8, 1.4 s. */
    fun loadingDot(
        reduceMotion: Boolean = false,
        delayMillis: Int = 0,
    ): AnimationSpec<Float> =
        loop(ReEndKeyframe.LoadingDot, reduceMotion, delayMillis = delayMillis)

    /**
     * Fase 0 → 1 del jitter `glitch` (3 s por defecto). Las capas cian/roja y
     * los offsets se resuelven en `ReEndGlitchText`; para intensidades
     * alternativas usar [durationMillis] 1200/3000/6000.
     */
    fun glitch(
        reduceMotion: Boolean = false,
        durationMillis: Int = ReEndKeyframe.Glitch.durationMillis,
    ): AnimationSpec<Float> =
        loop(ReEndKeyframe.Glitch, reduceMotion, durationMillis = durationMillis)

    /** Parpadeo duro de cursor (1 s, `step-end`): alpha 1 en 0–50 %, 0 en 50–100 %. */
    fun cursorBlink(reduceMotion: Boolean = false): AnimationSpec<Float> {
        if (reduceMotion) return snap()
        return cursorBlinkLoop()
    }

    /**
     * Variante de [cursorBlink] para `rememberInfiniteTransition`, que exige
     * [InfiniteRepeatableSpec]. No consulta `reduceMotion`: úsala solo cuando el
     * llamador ya decidió no animar (o pásala a `reEndInfiniteFloat`).
     */
    fun cursorBlinkLoop(): InfiniteRepeatableSpec<Float> =
        infiniteRepeatable(
            animation = keyframes {
                durationMillis = ReEndKeyframe.CursorBlink.durationMillis
                1f at 0
                1f at 500
                0f at 501
                0f at 1000
            },
            repeatMode = RepeatMode.Restart,
        )

    /** Fase 0 → 1 del glow (radio 8 → 20 dp, alpha 0.2 → 0.4), 2 s. */
    fun pulseGlow(reduceMotion: Boolean = false): AnimationSpec<Float> =
        loop(ReEndKeyframe.PulseGlow, reduceMotion)

    /**
     * `animate-pulse` de Tailwind: opacidad 1 → 0.5 → 1.
     *
     * El ciclo completo dura 2 s ([ReEndKeyframe.PulseGlow]): 1 s por tramo con
     * [RepeatMode.Reverse]. No es el glow de caja (`pulseGlow`), sino el pulso
     * de opacidad usado por cursores, dots de estado y contadores.
     */
    fun pulseAlpha(
        reduceMotion: Boolean = false,
        durationMillis: Int = ReEndKeyframe.PulseGlow.durationMillis / 2,
        easing: Easing = ReEndEasing.pulse,
    ): AnimationSpec<Float> =
        if (reduceMotion) {
            snap()
        } else {
            pulseAlphaLoop(durationMillis = durationMillis, easing = easing)
        }

    /** Variante de [pulseAlpha] para `rememberInfiniteTransition` (spec infinita). */
    fun pulseAlphaLoop(
        durationMillis: Int = ReEndKeyframe.PulseGlow.durationMillis / 2,
        easing: Easing = ReEndEasing.pulse,
    ): InfiniteRepeatableSpec<Float> =
        infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = easing),
            repeatMode = RepeatMode.Reverse,
        )

    /** Fase 0 → 1 del shimmer de skeleton (`background-position` -200 % → 200 %), 1.5 s. */
    fun skeletonShimmer(reduceMotion: Boolean = false): AnimationSpec<Float> =
        loop(ReEndKeyframe.SkeletonShimmer, reduceMotion)

    /**
     * Rotación del diamante, 0.8 s por defecto. El `DiamondLoader` usa
     * duraciones de 1.2/1.6/2.0 s por anillo.
     */
    fun diamondSpin(
        reduceMotion: Boolean = false,
        durationMillis: Int = ReEndKeyframe.DiamondSpin.durationMillis,
    ): AnimationSpec<Float> =
        loop(ReEndKeyframe.DiamondSpin, reduceMotion, durationMillis = durationMillis)

    /**
     * Deriva de partícula 0 → 1, 3 s por defecto. La demo web usa 2.5/3.5/4.5 s;
     * usar [particleFastMillis]/[particleMediumMillis]/[particleSlowMillis].
     */
    fun particleDrift(
        reduceMotion: Boolean = false,
        durationMillis: Int = ReEndKeyframe.ParticleDrift.durationMillis,
    ): AnimationSpec<Float> =
        loop(ReEndKeyframe.ParticleDrift, reduceMotion, durationMillis = durationMillis)

    /** Barrido vertical HUD (`top` -5 % → 105 %), 2 s lineal. */
    fun scanLine(
        reduceMotion: Boolean = false,
        durationMillis: Int = ReEndKeyframe.ScanLine.durationMillis,
    ): AnimationSpec<Float> =
        loop(ReEndKeyframe.ScanLine, reduceMotion, durationMillis = durationMillis)

    /**
     * Barras de frecuencia (`scaleY 0.15 → 1`, origen inferior).
     * Duraciones normativas: [frequencyBarSlowMillis] / [frequencyBarMediumMillis] /
     * [frequencyBarFastMillis]. Usa `RepeatMode.Reverse` (`alternate`).
     */
    fun frequencyBar(
        reduceMotion: Boolean = false,
        durationMillis: Int = frequencyBarMediumMillis,
    ): AnimationSpec<Float> =
        loop(
            keyframe = ReEndKeyframe.FrequencyBar,
            reduceMotion = reduceMotion,
            durationMillis = durationMillis,
        )

    // ── Keyframes especiales ────────────────────────────────────────────────
    /**
     * Error de validación: 0 → -A → +A → -A → +A → 0 en 400 ms.
     *
     * [amplitude] se expresa en las mismas unidades que el consumidor; para
     * `graphicsLayer.translationX` (px) usar
     * `shakeAmplitude.toPx()` como amplitud.
     */
    fun shake(
        reduceMotion: Boolean = false,
        amplitude: Float = 4f,
    ): AnimationSpec<Float> {
        if (reduceMotion) return snap()
        return keyframes {
            durationMillis = ReEndKeyframe.Shake.durationMillis
            0f at 0
            (-amplitude) at 80 using ReEndEasing.sharp
            amplitude at 160 using ReEndEasing.sharp
            (-amplitude) at 240 using ReEndEasing.sharp
            amplitude at 320 using ReEndEasing.sharp
            0f at 400 using ReEndEasing.sharp
        }
    }

    /**
     * Delays de una fila de dots de carga: `0, step, 2*step, …`.
     * El valor normativo es 150 ms (también se usa 200 ms).
     */
    fun loadingDotDelays(count: Int, stepMillis: Int = 150): List<Int> =
        List(count.coerceAtLeast(0)) { it * stepMillis }

    /**
     * Spec de loop infinito para usar directamente con
     * `rememberInfiniteTransition` (que exige [InfiniteRepeatableSpec]).
     *
     * **No comprueba `reduceMotion`**: úsalo solo dentro de una rama en la que
     * ya se decidió iniciar el bucle. Para el flujo normal usa las funciones
     * específicas (`rotate`, `pulseGlow`, …), que devuelven `snap()` cuando
     * `reduceMotion` está activo.
     */
    fun <T> loopSpec(
        keyframe: ReEndKeyframe,
        durationMillis: Int = keyframe.durationMillis,
        delayMillis: Int = 0,
    ): InfiniteRepeatableSpec<T> {
        val repeatMode = when (keyframe.repeat) {
            ReEndMotionRepeat.Alternate -> RepeatMode.Reverse
            ReEndMotionRepeat.Infinite, ReEndMotionRepeat.Once -> RepeatMode.Restart
        }
        return infiniteRepeatable(
            animation = tween(
                durationMillis = durationMillis,
                delayMillis = delayMillis,
                easing = keyframe.easing,
            ),
            repeatMode = repeatMode,
        )
    }

    // ── Implementación común ────────────────────────────────────────────────
    private fun <T> finite(keyframe: ReEndKeyframe, reduceMotion: Boolean): FiniteAnimationSpec<T> =
        if (reduceMotion) {
            snap()
        } else {
            tween(durationMillis = keyframe.durationMillis, easing = keyframe.easing)
        }

    private fun <T> loop(
        keyframe: ReEndKeyframe,
        reduceMotion: Boolean,
        delayMillis: Int = 0,
        durationMillis: Int = keyframe.durationMillis,
    ): AnimationSpec<T> =
        if (reduceMotion) {
            snap()
        } else {
            loopSpec(
                keyframe = keyframe,
                durationMillis = durationMillis,
                delayMillis = delayMillis,
            )
        }
}
