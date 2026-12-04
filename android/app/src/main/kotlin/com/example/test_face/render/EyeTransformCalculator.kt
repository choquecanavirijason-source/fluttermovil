package com.example.test_face.render

import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Quaternion
import kotlin.math.abs
import kotlin.math.hypot

/** Transformación final (posición, rotación, escala) lista para aplicar a un `ModelNode`. */
data class EyeTransform(
    val position: Float3,
    val rotation: Quaternion,
    val scale: Float3,
    /** [EyeLandmarks.opennessRatio] del frame — 1f por defecto (abierto) si
     * el llamador no lo asigna. Lo usa [LashRenderer] para atenuar la escala
     * al parpadear en vez de dejar que la geometría casi cerrada lo haga de
     * forma implícita. */
    val opennessRatio: Float = 1f,
    /** Curva de ajuste del párpado superior para el doblado del mesh (ver
     * [LashMeshBender]) — `null` si no hay suficientes puntos para un
     * ajuste significativo en este frame. NO se suaviza por
     * [EyeTrackingFilter]/[PoseInterpolator]: se propaga tal cual del frame
     * más reciente, igual que [opennessRatio]. */
    val lashLineCurve: LashLineCurve? = null,
    /** Ancho real del ojo en píxeles de imagen (`EyeAnchor.widthPx`) — ver
     * [LashMeshBender], necesario para convertir [lashLineCurve] (en
     * píxeles) a unidades locales del mesh. */
    val eyeWidthPx: Float = 0f,
    /** Unidades de mundo por píxel de la imagen de análisis, a la
     * profundidad del ojo en este frame (`eyeWidthWorld / widthPx`, sin el
     * multiplicador de ancho ni la corrección por giro). `0` = no calculado
     * (camino de malla). Lo usa [LashRenderer] para convertir el
     * desplazamiento de ojo cerrado, que está en píxeles. */
    val worldPerImagePx: Float = 0f,
    /** `false` cuando el ojo está lo bastante cerrado como para que la
     * geometría del párpado de este frame ya no describa un párpado abierto
     * — ver [OpennessTracker.update]/[LidShape]. NO decide si la pestaña se
     * ve (eso ya no depende del parpadeo): decide si su FORMA se re-mide o
     * se reusa la última buena, y por lo tanto si [LashMeshBender] tiene que
     * volver a doblar la malla.
     *
     * Se decide UNA vez por frame en [FaceRenderPipeline] (que es donde vive
     * el tracker por ojo) y se propaga tal cual por
     * [EyeTrackingFilter]/[PoseInterpolator], igual que [opennessRatio]: no
     * se suaviza ni se interpola, es un booleano con su propia histéresis. */
    val lidShapeTrusted: Boolean = true,
    /** Apertura NORMALIZADA del ojo en este frame: `0` = cerrado, `1` =
     * abierto, relativa a la línea base de la persona (ver
     * [OpennessTracker.normalizedOpenness]). Distinta de [opennessRatio], que
     * es el alto/ancho CRUDO y depende de la forma del ojo.
     *
     * La consume [LidDropRotation] para girar la pestaña hacia abajo a medida
     * que el párpado baja. Se COPIA por todo el pipeline sin filtrar ni
     * interpolar, igual que [opennessRatio] y [lidShapeTrusted]: el suavizado
     * que necesita es el de [PoseFollower.closedAmount], a tasa de pantalla, y
     * la extrapolación de [PoseInterpolator] sería directamente nociva acá
     * (un parpadeo no se predice). */
    val normalizedOpenness: Float = 1f,
    /** Current closed-lid contour, used only for mesh shape. Never latched
     * into the open-eye shape/filter or used to calculate the rigid pose. */
    val closedLashLineCurve: LashLineCurve? = null,
    /** Current upper-lid points, unprojected with this frame's camera. */
    val attachmentWorldLine: List<Float3>? = null,
    /** true si el canto EXTERNO es el último punto de [attachmentWorldLine]
     * (la línea va ordenada por X en el marco derecho). Lo usa el afinado de
     * puntas para saber cuál extremo es el lagrimal. */
    val lateralAtLineEnd: Boolean = true,
    /** Sobrante de la banda en la esquina externa para ESTE ojo (fracción
     * del largo de la línea), según su forma — ver
     * [RendererConfiguration.LASH_ROOT_END_OVERSHOOT_OUTER_NARROW_EXTRA]. */
    val outerOvershoot: Float = RendererConfiguration.LASH_ROOT_END_OVERSHOOT_OUTER,
)

/**
 * Combina el ancla 2D del ojo ([EyeAnchor]), su plano/orientación local
 * ([EyePlane]) y la pose de cabeza ([HeadPose]) en la transformación 3D
 * final del modelo de pestañas: profundidad dinámica, rotación completa por
 * plano/normal, y escala corregida por escorzo cuando la cabeza gira.
 *
 * X/Y/escala se derivan de la [CameraProjection] real de Filament (ver
 * Fase 1 del plan de motor) — NO de un mapeo lineal con constantes de
 * calibración. Esto reemplaza el intento anterior con
 * `WORLD_SCALE_X`/`WORLD_SCALE_Y`, que era una proyección ortográfica
 * encubierta válida solo a la distancia exacta en la que se calibraron esas
 * constantes (ver auditoría, Hallazgo #1): al moverse la cara hacia/desde la
 * cámara, esa aproximación se desalineaba porque nunca dependía de la
 * profundidad real. Con des-proyección real, la posición y el ancho medido
 * en mundo son correctos a cualquier distancia, sin ninguna constante de
 * "escala de mundo" que recalibrar.
 */
object EyeTransformCalculator {

    fun compute(
        headPose: HeadPose,
        eyePlane: EyePlane,
        anchor: EyeAnchor,
        imageWidth: Float,
        imageHeight: Float,
        naturalSpan: Float,
        camera: CameraProjection,
        /** Corrección fina por ojo, como fracción del ancho de pantalla
         * ([0,1]). Ver [RendererConfiguration.RIGHT_EYE_X_NUDGE]. */
        xNudgeNormalized: Float = 0f,
        /** [EyeModelSlot.rootLocalY] — la raíz real de la pestaña en
         * unidades locales del `.glb` (mismo sistema que [naturalSpan]),
         * NO el origen (0,0,0) del modelo. `0f` si el mesh todavía no
         * terminó de parsear (degrada a anclar el origen, comportamiento
         * anterior). Ver [RawMesh]/[EyeModelSlot] para la evidencia de por
         * qué el origen del `.glb` no coincide con la raíz visual. */
        rootLocalY: Float = 0f,
    ): EyeTransform {
        val nx = (anchor.point.x / imageWidth) + xNudgeNormalized
        // Y de imagen crece hacia abajo: restar sube el ancla. Ver
        // [RendererConfiguration.LASH_VERTICAL_NUDGE_EYE_WIDTHS].
        val ny = (anchor.point.y -
            anchor.widthPx * RendererConfiguration.LASH_VERTICAL_NUDGE_EYE_WIDTHS) / imageHeight
        // NDC: X crece a la derecha [-1,1] igual que la imagen; Y de imagen
        // crece hacia abajo pero NDC (OpenGL/Filament) crece hacia arriba,
        // de ahí el signo invertido en ndcY.
        val ndcX = 2f * nx - 1f
        val ndcY = 1f - 2f * ny

        val worldZ = headPose.position.z.coerceIn(
            RendererConfiguration.MIN_DEPTH,
            RendererConfiguration.MAX_DEPTH,
        )
        val position = camera.unproject(ndcX, ndcY, worldZ)

        // Corrección de escorzo (foreshortening): cuánto de frente mira el
        // Se mide sobre el eje RIGHT del ojo, no sobre la normal.
        //
        // ANTES usaba `abs(eyePlane.normal.z)`. La normal cambia con el giro
        // (yaw) Y con el cabeceo (pitch) por igual, pero esta corrección
        // escala el ANCHO — y el ancho del ojo solo se escorza al GIRAR la
        // cabeza, no al subirla o bajarla. El cabeceo es una rotación
        // ALREDEDOR del propio eje `right`, así que no acorta nada en esa
        // dirección.
        //
        // Con la normal, mirar la cámara desde abajo o desde arriba metía
        // hasta un 2.2x de ensanchado que no correspondía: la pestaña salía
        // estirada y fina, más ancha que el ojo (reportado en dispositivo
        // justo en esos ángulos, mientras de frente se veía bien).
        //
        // La longitud de la proyección de `right` sobre el plano de imagen
        // (XY, con la cámara mirando por -Z) es exactamente cuánto del ancho
        // sobrevive en la imagen: 1 de frente, cos(yaw) al girar, y sin
        // cambio al cabecear. Mismo criterio geométrico que usa
        // `FaceRenderPipeline.foreshorteningCorrectedOpenness` para el alto.
        val facingFactor = hypot(eyePlane.right.x, eyePlane.right.y)
            .coerceAtLeast(0.35f)
        val tiltCorrection = (1f / facingFactor).coerceAtMost(2.2f) *
            RendererConfiguration.HEAD_TILT_MULTIPLIER

        // Ancho real del ojo en unidades de mundo: se des-proyectan los dos
        // bordes del ojo a la MISMA profundidad y se mide la distancia real
        // entre ellos — físicamente correcto a cualquier distancia de
        // cámara, sin ninguna constante de "escala de mundo".
        val ndcXLeftEdge = 2f * (nx - (anchor.widthPx / 2f) / imageWidth) - 1f
        val ndcXRightEdge = 2f * (nx + (anchor.widthPx / 2f) / imageWidth) - 1f
        val eyeWidthWorld = camera.worldDistanceAtDepth(ndcXLeftEdge, ndcXRightEdge, ndcY, worldZ)

        val desiredWorldWidth = eyeWidthWorld * RendererConfiguration.WIDTH_MULTIPLIER * tiltCorrection
        val rawScale = if (naturalSpan > 0f) desiredWorldWidth / naturalSpan else 1f
        val scaleFactor = if (rawScale.isFinite() && rawScale > 0f) rawScale else 1f
        // Escala Y (volumen/grosor) por separado de X/Z (ancho/profundidad):
        // sube el eje Y local del modelo un poco más que el resto, para que
        // se vea más lleno sin estirarlo más allá de las esquinas del ojo
        // en X (ver RendererConfiguration.HEIGHT_VOLUME_MULTIPLIER).
        val scaleY = scaleFactor * RendererConfiguration.HEIGHT_VOLUME_MULTIPLIER

        // RESTAURADO 2026-08-10: el `.glb` está centrado en su bounding box
        // (minY = -maxY, verificado), pero la RAÍZ VISUAL real del mesh (la
        // banda densa donde nace la fibra) está muy por debajo de ese centro
        // — confirmado con histograma de densidad de vértices en Y (sección
        // 5.1 del doc, confirmado en dispositivo real 2026-07-24). Anclar el
        // CENTRO geométrico en `position` (como hacía una versión sin
        // commitear de este archivo, encontrada en esta sesión) reintroduce
        // exactamente ese bug: la mitad superior/dispersa del abanico de
        // fibras queda cerca del ancla y la mitad inferior/densa (la raíz
        // real) cuelga lejos de la línea de pestañas real — visible en
        // dispositivo como el modelo "flotando" desconectado del párpado.
        // `rootLocalY` es negativo (está por debajo del origen local) y usa
        // `scaleY`, no `scaleFactor` (el desplazamiento de la raíz es a lo
        // largo del eje Y del modelo — ver sección 5.3), así que el signo
        // menos desplaza el origen hacia ARRIBA la distancia justa para que
        // sea la RAÍZ, no el centro, la que quede en `position`.
        val rootCorrectedPosition = position - eyePlane.up * (scaleY * rootLocalY)

        return EyeTransform(
            position = rootCorrectedPosition,
            rotation = eyePlane.rotation,
            scale = Float3(scaleFactor, scaleY, scaleFactor),
            worldPerImagePx = if (anchor.widthPx > 0f && eyeWidthWorld.isFinite()) eyeWidthWorld / anchor.widthPx else 0f,
        )
    }
}
