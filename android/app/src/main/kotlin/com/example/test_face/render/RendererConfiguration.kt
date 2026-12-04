package com.example.test_face.render

import dev.romainguy.kotlin.math.Float3

/**
 * Parámetros del motor de render optimizados para LATENCIA MÍNIMA.
 *
 * Filosofía: el One Euro Filter SOLO debe eliminar el micro-jitter de
 * MediaPipe, sin agregar lag perceptible. La predicción forward en
 * PoseInterpolator se encarga del resto de la compensación.
 *
 * El minCutoff alto (3.0Hz) hace que el filtro sea casi transparente:
 * señales que cambian más lento que 3Hz (movimiento lento de cabeza)
 * pasan sin casi ningún suavizado → CERO lag perceptible.
 */
object RendererConfiguration {
    /** Temporary high-contrast material for root-position comparisons. */
    const val LASH_DIAGNOSTIC_COLOR_ENABLED = false

    /** Fracción del largo de la línea de pestañas que la banda del modelo
     * sobresale en CADA punta (ver LashMeshBender, root binding). 0 = de
     * punta a punta exacto; con 0 las fibras quedaban ~5 px antes de la
     * comisura. Subir si sigue corto, bajar si se pasa del ojo. */
    const val LASH_ROOT_END_OVERSHOOT = 0.0f

    /** Sobrante extra de la banda SOLO en la esquina EXTERNA (fracción del
     * largo de la línea): la banda sigue el párpado un poco más allá del
     * canto que marca MediaPipe, donde todavía nacen pestañas reales. El
     * lagrimal no cambia. 0 = sin sobrante externo. */
    const val LASH_ROOT_END_OVERSHOOT_OUTER = 0.11f

    /** Cola EXTRA de la banda en la esquina externa para ojos rasgados
     * (escala con la forma del ojo abierto, igual criterio que
     * [LashLineExtension.narrowness]: 0 en ojos redondos … completo en
     * rasgados/estrechos). Así la cola se adapta a cada tipo de ojo: los
     * redondos casi no la necesitan y en los rasgados el párpado sigue más
     * allá del canto. Total = [LASH_ROOT_END_OVERSHOOT_OUTER] + esto × forma. */
    const val LASH_ROOT_END_OVERSHOOT_OUTER_NARROW_EXTRA = 0.06f

    /** Giro máximo (grados) de la prolongación de la línea más allá de la
     * punta. La prolongación sigue la MISMA curvatura del párpado en su
     * extremo (un arco), no una recta: en ojos redondos baja abrazando el
     * ojo y en rasgados sigue casi derecha. Este tope evita que una
     * curvatura ruidosa la enrosque. */
    const val LASH_ROOT_EXTENSION_MAX_TURN_DEG = 45f

    /** Suavizado de la línea de raíz (LashRootBinding): cuánto se acerca
     * cada punto interior del párpado al promedio de sus vecinos antes de
     * trazar la curva. 0 = pasa exacto por los landmarks (con su temblor);
     * 0.5 = filtro [1,2,1]/4. Las puntas (comisuras) nunca se mueven. Subir
     * si la curva se ve ondulada; bajar si se despega del párpado. */
    // 0.5 → 0.25 (2026-11-30): en la esquina externa, donde el párpado baja
    // rápido, el suavizado aplanaba la línea y la despegaba del párpado (se
    // veía la base de las pestañas reales entre lo rosa y el ojo).
    const val LASH_ROOT_LINE_SMOOTHING = 0.25f

    /** Cola de la línea de pestañas más allá del canto externo, como
     * fracción de la distancia entre cantos, para TODOS los ojos (ver
     * LashLineExtension). MediaPipe marca la esquina de la abertura, no el
     * final del párpado. Bajar si las pestañas se salen del ojo. */
    const val LASH_LINE_TAIL_BASE = 0.0f

    /** Cola EXTRA para ojos rasgados (escala con la forma, ver
     * LASH_LINE_TAIL_ROUND_RATIO / _NARROW_RATIO): su cola es más larga. */
    const val LASH_LINE_TAIL_NARROW_EXTRA = 0.0f

    /** Dirección de la cola: 0 = sigue la tangente del párpado en el canto,
     * 1 = sigue el eje lagrimal→canto. Solo el eje formaba una "uña" en ojos
     * redondos; solo la tangente la hundía hacia la mejilla. */
    const val LASH_LINE_TAIL_AXIS_BLEND = 0.5f

    /** Separación mínima entre puntos de la línea de raíz (fracción del
     * largo): puntos más juntos se descartan. Casi encimados, la tangente
     * del spline se disparaba y estiraba las fibras de la punta. */
    // 0.04 → 0.02 (2026-11-30): con 0.04 se descartaba el punto del párpado más cercano a la esquina externa
    // y la curva iba directo al canto, pasando por ENCIMA del borde del párpado (quedaba una franja sin cubrir).
    const val LASH_ROOT_LINE_MIN_GAP = 0.02f

    /** Afinado de las puntas de la banda (ver LashMeshBender): en este tramo
     * final de cada extremo (fracción del largo de la línea) las fibras se
     * acortan hasta [LASH_END_TAPER_MIN] de su altura. 0 = sin afinado
     * (fibras largas cortadas de golpe en la esquina). */
    const val LASH_END_TAPER_SPAN = 0.15f

    /** Altura de la fibra en la punta misma, relativa a la original. */
    const val LASH_END_TAPER_MIN = 0.5f

    /** ¿El afinado de puntas se aplica también en la esquina EXTERNA?
     * false (2026-11-30): solo en el lagrimal. En una extensión real las
     * fibras externas son las más largas y se abren hacia la sien; afinarlas
     * a la mitad dejaba la esquina externa sin cubrir aunque el diseño del
     * estilo las pidiera largas. true = comportamiento anterior (las dos
     * puntas afinadas por igual). */
    const val LASH_END_TAPER_OUTER = false

    /** Con [LASH_END_TAPER_OUTER] = false: altura de la fibra en la punta
     * EXTERNA, relativa a la original. Suave (0.8) para que la banda no
     * termine cortada de golpe pero las fibras externas sigan largas.
     * Vale igual para todos los ojos y estilos (fracción, no píxeles). */
    const val LASH_END_TAPER_OUTER_MIN = 0.8f

    /** Cuánto se orienta cada fibra perpendicular al borde del párpado en
     * vez de vertical (ver LashMeshBender, root binding). 0 = todas
     * verticales (en la esquina externa quedaban paradas contra el borde
     * inclinado, "forzadas"); 1 = perpendicular exacta (abanico completo).
     * 0.6 → 0.4: con la cara en tres cuartos la esquina externa se torcía
     * hacia la sien (sumado al barrido propio del estilo). */
    const val LASH_FIBER_FOLLOW_NORMAL = 0.4f

    /** Inclinación hacia adelante (hacia la cámara) de la fibra en la RAÍZ,
     * en grados; baja hacia la punta (ver LashMeshBender y
     * [LASH_PROJECTION_TIP_FRACTION]). Una pestaña
     * natural sale del párpado hacia adelante y se curva hacia arriba; con 0
     * las fibras nacen verticales y se ven "paradas" a 90°. Subir = más
     * proyectada (y más corta vista de frente). */
    const val LASH_PROJECTION_DEG = 95f

    /** Fracción de [LASH_PROJECTION_DEG] que conserva la PUNTA de la fibra.
     * 0 = la punta vuelve a vertical (la fibra termina justo encima de la
     * raíz y de frente se ve igual de recta: probado, no se notaba); 1 = la
     * fibra entera inclinada sin curva. */
    // 1.0 desde la curvatura paramétrica (receta g3, LashCurl): la curva ya
    // viene en la geometría (la fibra se dobla hacia el párpado), así que
    // esto queda como la DIRECCIÓN DE NACIMIENTO, igual en toda la fibra.
    // Con 0.5 se sumaba a la curvatura y la duplicaba.
    const val LASH_PROJECTION_TIP_FRACTION = 1.0f

    /** true: el doblez de la fibra (curvatura) se estira igual que su largo
     * (HEIGHT_VOLUME_MULTIPLIER), así cada curva se ve con su forma real.
     * false: comportamiento anterior (curvas aplanadas, casi iguales). */
    const val LASH_CURL_ISOTROPIC = true

    /** Desde esta proporción alto/ancho del ojo abierto, sin cola EXTRA
     * (redondos; `pruebas/ojos` 04 = 0.41). */
    const val LASH_LINE_TAIL_ROUND_RATIO = 0.38f

    /** Hasta esta proporción, cola extra completa (rasgados/estrechos):
     * 03 largos estrechos = 0.23; 02 largos = 0.31 queda a la mitad. */
    const val LASH_LINE_TAIL_NARROW_RATIO = 0.24f

    // ── Modo SINCRONIZADO ("estilo TikTok") ─────────────────────────────
    //
    // `true`: la cámara se dibuja DENTRO de Filament (alta resolución, ver
    // [CameraBackground] y PreviewFrameRing) mostrando el fotograma
    // capturado en el MISMO instante que analizó MediaPipe, y la pose de las
    // pestañas se escribe junto con él. Imagen y pestañas cambian siempre
    // juntas: no se despegan al mover la cabeza y no hace falta predecir la
    // pose (PoseInterpolator) ni ocultarla al moverse (MotionGate).
    //
    // Requiere Android 10+; en versiones anteriores y en el modo clienta
    // echada (análisis girado 180°) se usa el camino de siempre.
    // `false` = comportamiento anterior, sin cambios.
    const val FRAME_SYNC_MODE = true

    /** Modo sincronizado: la pose igual pasa por el One Euro
     * ([EyeTrackingFilter]) para quitar el temblor de MediaPipe. */
    const val FRAME_SYNC_USE_POSE_FILTER = true

    /** Modo sincronizado: invierte la coordenada vertical de la textura de
     * cámara (convención de origen de las texturas externas). Si la imagen
     * se ve cabeza abajo, cambiar este valor. */
    const val FRAME_SYNC_FLIP_V = true

    /** Modo sincronizado: invierte la coordenada horizontal de la textura.
     * El fondo tiene que verse en espejo, como el análisis de MediaPipe. */
    const val FRAME_SYNC_FLIP_U = true

    /** Modo sincronizado: cuánto puede quedar la pestaña filtrada detrás de
     * la pose real (ver [SyncPoseClamp]). Más chico = más pegada pero con
     * más temblor quieta; más grande = más estable pero se despega al
     * moverse. Posición en anchos de ojo, rotación en grados, escala en
     * fracción. */
    const val FRAME_SYNC_MAX_POSITION_LAG_SPANS = 0.03f
    const val FRAME_SYNC_MAX_ROTATION_LAG_DEG = 2.0f
    const val FRAME_SYNC_MAX_SCALE_LAG_FRACTION = 0.03f

    // ── One Euro Filter: balance estabilidad/respuesta ──────────────────
    //
    // PROBLEMA resuelto: con minCutoff=3.0Hz el filtro era casi transparente
    // y el jitter de MediaPipe pasaba directo al modelo, causando movimiento
    // errático ("pestañas locas"). Con 1.8Hz hay suficiente suavizado para
    // limpiar el jitter sin agregar lag visible en movimiento normal.
    //
    // minCutoff = 1.8Hz → τ ≈ 88ms en reposo (suaviza jitter de landmarks)
    // Target rápido = 20Hz → τ ≈ 8ms (movimiento rápido responde bien)

    /**
     * Corte del pasabajos que suaviza la ESTIMACIÓN DE VELOCIDAD interna de
     * [OneEuroFilter] — no la señal, sino la derivada que decide cuánto se
     * abre el corte de la señal.
     *
     * ERA 1.0 Hz (el default del paper de One Euro) y ese era el origen
     * principal del "delay al moverse" reportado en dispositivo. A 1 Hz esa
     * derivada tiene τ ≈ 159 ms: cuando la persona ARRANCA a moverse, el
     * filtro tarda ~150 ms en enterarse de que hay velocidad, y durante todo
     * ese tramo sigue suavizando con el corte de reposo (1.8 Hz, τ ≈ 88 ms).
     * O sea que justo en el instante en que la latencia se nota —el arranque
     * del movimiento— el filtro estaba en su modo MÁS lento, y la parte
     * adaptativa (que existe precisamente para eso) llegaba tarde.
     *
     * A 6 Hz la derivada tiene τ ≈ 27 ms: el filtro reconoce el movimiento
     * dentro del primer par de resultados de MediaPipe y abre el corte casi
     * de inmediato. El costo teórico es que un pico de ruido en la derivada
     * abre el corte sin que haya movimiento real; en la práctica eso es un
     * frame de suavizado más flojo, invisible al lado de los ~90 ms de lag
     * que quita.
     *
     * CALIBRACIÓN: si aparece jitter en reposo que antes no estaba, BAJAR
     * hacia 3-4 Hz antes de tocar [POSITION_MIN_CUTOFF].
     */
    const val ONE_EURO_D_CUTOFF = 6.0f

    private const val FAST_MOTION_TARGET_CUTOFF_HZ = 20f

    // ── Cómo se reparten los dos parámetros (calibración 2026-10-28) ────
    //
    // En One Euro cada síntoma tiene SU perilla, y no hay que mezclarlas:
    //  - temblor en REPOSO      → minCutoff (bajarlo suaviza más en quieto);
    //  - pestaña que se queda atrás al ARRANCAR → beta (subirlo abre antes el
    //    corte). Beta casi no influye en reposo, porque ahí la velocidad ≈ 0.
    //
    // Síntoma reportado: "quieto, muevo la cabeza, la pestaña se queda
    // congelada un instante y después salta". Era beta: la referencia de
    // velocidad estaba en "1 m/s" de unidades de mundo, muy por encima de un
    // giro de cabeza real, así que al arrancar el corte seguía cerca de
    // 1.8 Hz (τ ≈ 88 ms). Ahora la velocidad se mide en ANCHOS DE OJO por
    // segundo (ver [EyeTrackingFilter.apply]) y la referencia es la misma
    // que [MOTION_GATE_POSITION_HIDE_SPANS_PER_SEC] ya había calibrado en
    // dispositivo como "movimiento claro": 2 anchos/s.
    //
    // Con dCutoff = 6 Hz y resultados a ~30 Hz, la derivada filtrada llega a
    // ~55% de la velocidad real en el PRIMER resultado: a 3 anchos/s el
    // corte ya pasa de 1.8 a ~16 Hz (τ ≈ 10 ms) desde ese primer frame.
    //
    // CALIBRACIÓN (mirar `filtro=` en el log PRESUPUESTO_LATENCIA, que es
    // τ = 1/(2π·fc)):
    //  - todavía se queda atrás al arrancar → BAJAR FAST_MOTION_POSITION_SPANS_PER_SEC
    //    (1.5, luego 1.0);
    //  - tiembla quieta y en reposo `filtro=` cae por debajo de ~60 ms → el
    //    ruido de MediaPipe está abriendo el corte: SUBIR esa referencia
    //    (2.5-3) antes que tocar POSITION_MIN_CUTOFF;
    //  - tiembla quieta con `filtro=` ~88 ms → recién ahí bajar
    //    POSITION_MIN_CUTOFF (1.5, luego 1.2).

    // ── Modo ultra-reactivo (2026-10-28, Note 10+) ──────────────────────
    // Reporte: arrastre de ~110 ms al girar rápido. Con MediaPipe a 8-10
    // resultados/s, cada resultado que el filtro tarda en abrirse son
    // ~100 ms de pestaña detrás. Se BAJAN a la mitad las referencias de
    // velocidad de posición y rotación (beta ×2): el corte llega a 20 Hz
    // (τ ≈ 8 ms, casi transparente a 10 Hz de muestreo) con la mitad de
    // velocidad. Los minCutoff NO cambian — en reposo la velocidad ≈ 0 y beta
    // no actúa, así que el temblor quieto queda igual.
    //
    // Si aparece temblor quieto que antes no estaba: es ruido de la derivada
    // abriendo el corte; volver hacia 1.5 / 0.55 antes de tocar minCutoff.

    const val POSITION_MIN_CUTOFF = 1.8f
    /** Velocidad (en anchos de ojo por segundo) a la que el corte de
     * posición llega a [FAST_MOTION_TARGET_CUTOFF_HZ]. Era 2.0 (beta 9.1);
     * 1.0 → beta 18.2. */
    const val FAST_MOTION_POSITION_SPANS_PER_SEC = 1.0f
    const val POSITION_BETA =
        (FAST_MOTION_TARGET_CUTOFF_HZ - POSITION_MIN_CUTOFF) / FAST_MOTION_POSITION_SPANS_PER_SEC

    const val ROTATION_MIN_CUTOFF = 1.5f
    /** En componentes de cuaternión por segundo (≈ medio radián por
     * segundo). ERA 1.5 (≈170°/s para abrir del todo); 0.75 ≈ 85°/s, que es
     * un giro de cabeza normal. Las rotaciones ya eran adimensionales, así
     * que acá solo cambia la referencia, no la unidad. 0.4 (≈45°/s, modo
     * ultra-reactivo de arriba) → beta 46 (era 24.7). */
    const val FAST_MOTION_ROTATION_VELOCITY = 0.4f
    const val ROTATION_BETA =
        (FAST_MOTION_TARGET_CUTOFF_HZ - ROTATION_MIN_CUTOFF) / FAST_MOTION_ROTATION_VELOCITY

    const val SCALE_MIN_CUTOFF = 1.5f
    /** En fracción de la propia escala por segundo (acercarse o alejarse de
     * la cámara): 1.0 = el ojo cambiando de tamaño un 100% en un segundo. */
    private const val FAST_MOTION_SCALE_FRACTION_PER_SEC = 1.0f
    const val SCALE_BETA =
        (FAST_MOTION_TARGET_CUTOFF_HZ - SCALE_MIN_CUTOFF) / FAST_MOTION_SCALE_FRACTION_PER_SEC

    // ── Profundidad ─────────────────────────────────────────────────────
    const val MIN_DEPTH = -2.2f
    const val MAX_DEPTH = -0.35f
    const val FACE_DISTANCE_MULTIPLIER = 1.0f

    // ── Escala del modelo ───────────────────────────────────────────────
    // 1.15f (2026-09-02): medido con el overlay de landmarks en dispositivo,
    // el ojo real da W=44px y con 1.8f el modelo se renderizaba a 79px — un
    // 80% más ancho que el ojo, desbordando por ambas esquinas. Ese desborde
    // hacia el lagrimal es lo que se leía como "corrida a la nariz", y es lo
    // que NOSE_AVOID_SHIFT intentaba tapar empujando todo hacia la sien en
    // vez de corregir la causa. 1.15 = apenas más ancho que el ojo, que es
    // como se ve una extensión real (sobresale un poco en la esquina externa).
    const val WIDTH_MULTIPLIER = 1.15f
    // HEIGHT_OFFSET = 0.12: mueve el ancla 12% de la altura del ojo hacia arriba
    // desde el centroide. Como rootLocalY=0 (centro del modelo en el ancla),
    // esto sitúa el centro del modelo en la línea real de pestañas (borde inferior
    // del párpado superior, donde nacen las pestañas reales).
    // 2026-09-03: pasa de -0.15f a 0f. Con la fórmula
    // `anchorY = meanY - height * HEIGHT_OFFSET` y la Y de imagen creciendo
    // hacia abajo, un valor NEGATIVO BAJA el ancla — -0.15f la hundía un 15%
    // del alto del ojo por debajo del arco del párpado superior. Junto con el
    // canto que se coló en `EyeLandmarks.upperLid` (ver el fix 9..15 ahí),
    // eran los dos términos que metían la pestaña en la parte de abajo del
    // ojo, reportado en dispositivo con una marca de dónde debía ir.
    //
    // 0f = el ancla cae EXACTAMENTE en el centroide de los 7 puntos del arco
    // del párpado superior (173,157,158,159,160,161,246), que es la línea de
    // pestañas real — donde se pega una extensión. No es un valor elegido a
    // ojo: es la ausencia de desplazamiento artificial.
    //
    // Para mover desde acá: POSITIVO sube (hacia la ceja), NEGATIVO baja
    // (hacia el centro del ojo). La magnitud es fracción del alto del ojo, o
    // sea escala sola con la distancia a la cámara.
    //
    // (El valor anterior se había restaurado el 2026-09-02 como "la
    // configuración que funcionaba bien", pero eso fue medido cuando
    // `upperLid` todavía incluía el canto y arrastraba `meanY` hacia abajo:
    // compensaba un bug que ahora ya no existe.)
    const val HEIGHT_OFFSET = 0.0f
    const val HEAD_TILT_MULTIPLIER = 1.0f

    /**
     * Grados que la pestaña se levanta hacia ADELANTE (fuera de la cara)
     * desde el plano del párpado — ver [EyePlaneCalculator].
     *
     * 0f = el abanico queda plano contra el párpado, que es como estaba: de
     * frente se ve bien, pero desde abajo queda de canto y se proyecta como
     * una rayita. Una pestaña real nace en la línea y se levanta, por eso
     * desde abajo se ve MÁS.
     *
     * 30f es un punto de partida, NO un valor calibrado en dispositivo:
     * subir si desde abajo todavía se ve plana; bajar si de frente empieza a
     * verse despegada del párpado o demasiado hacia la cámara.
     */
    const val LASH_FORWARD_TILT_DEGREES = 0f
    // Multiplicador SOLO sobre el eje Y local del modelo (además del
    // scaleFactor isotrópico que ya iguala el ancho al ojo real) — le da
    // más volumen/grosor vertical a la pestaña sin estirarla más allá de
    // las esquinas del ojo en X (que es lo que pasaría si en cambio se
    // subiera WIDTH_MULTIPLIER, porque ese escala X/Y/Z por igual). 1.0 =
    // sin cambio. Ver EyeTransformCalculator: también se usa (no solo
    // WIDTH_MULTIPLIER×scaleFactor) para el desplazamiento de rootLocalY,
    // porque ese desplazamiento es a lo largo del mismo eje Y que ahora
    // tiene esta escala extra.
    const val HEIGHT_VOLUME_MULTIPLIER = 1.55f

    // ── Corrección por ojo ──────────────────────────────────────────────
    const val RIGHT_EYE_X_NUDGE = 0.0f
    const val LEFT_EYE_X_NUDGE = 0.0f

    // Corrección vertical en PANTALLA del ancla de la pestaña, como fracción
    // del ancho del ojo en la imagen (escala sola con la distancia a la
    // cámara). POSITIVO sube (hacia la ceja), NEGATIVO baja. Se aplica en
    // EyeTransformCalculator DESPUÉS del mapeo cover (FILL_CENTER), así que
    // es independiente del aspect ratio cámara/pantalla.
    // Calibrar contra el overlay de landmarks (LidLandmarkDebugPainter):
    // 0 = exactamente sobre el ancla. Referencia: un ojo mide ~30 mm de
    // ancho, así que 0.01 ≈ 0.3 mm.
    // 0.10f (2026-09-30): primera corrección por pestaña corrida hacia abajo.
    // 0.03f (2026-09-30): con 0.10 quedaba ~2 mm por encima en dispositivo.
    const val LASH_VERTICAL_NUDGE_EYE_WIDTHS = 0.0f

    // NOSE_AVOID_SHIFT = 0: sin desplazamiento horizontal del ancla.
    // El centro del modelo va exactamente sobre el centroide de los puntos verdes.
    // A 0f (2026-09-02): con el overlay de debug de landmarks activado se vio
    // que la pestaña quedaba desplazada hacia la sien respecto al arco verde
    // del párpado. 0.68 desplaza el ancla un 68% del ancho del ojo — con un
    // ojo de 45px medidos en el overlay, son ~30px de corrimiento. Se calibra
    // desde 0f hacia arriba SOLO si vuelve a invadir la nariz, verificando
    // contra los puntos verdes.
    const val NOSE_AVOID_SHIFT = 0.0f

    // LATERAL_LASH_OFFSET = 0: sin corrección lateral adicional.
    const val LATERAL_LASH_OFFSET = 0.0f

    // ── Parpadeo ────────────────────────────────────────────────────────
    const val EYE_CLOSED_OPENNESS_THRESHOLD = 0.12f
    const val EYE_OPEN_OPENNESS_THRESHOLD = 0.22f

    /**
     * Umbral de parpadeo RELATIVO al ojo de cada persona — ver
     * [OpennessTracker]. Reemplaza a los dos umbrales absolutos de arriba,
     * que quedan solo como referencia histórica.
     *
     * Los absolutos (0.12 / 0.22) asumían una forma de ojo. Medido en
     * dispositivo sobre un ojo rasgado, la apertura oscilaba entre 0.108 y
     * 0.198: cruzando el de "cerrado" todo el tiempo y sin llegar nunca al de
     * "abierto", o sea pestaña permanentemente atenuada y parpadeando entre
     * visible y oculta.
     *
     * Como fracciones de la propia base de la persona: por debajo del 30% de
     * su apertura normal se considera cerrado, por encima del 60% totalmente
     * abierto. Un parpadeo real lleva la relación casi a cero, así que sigue
     * detectándose; lo que ya no pasa es confundir "ojo rasgado" con "ojo
     * cerrado".
     */
    const val OPENNESS_CLOSED_FRACTION = 0.30f
    const val OPENNESS_OPEN_FRACTION = 0.60f

    /** Sube rápido (un valor más alto = el ojo está más abierto de lo que
     * creíamos) y baja muy lento: si bajara rápido, tras un par de parpadeos
     * la base sería la del ojo CERRADO y no se ocultaría nunca. Ver
     * [OpennessTracker]. */
    const val OPENNESS_BASELINE_RISE = 0.15f
    const val OPENNESS_BASELINE_DECAY = 0.9995f

    /** Muestras antes de confiar en la base. Mientras tanto no se atenúa: sin
     * base confiable es preferible mostrar la pestaña de más que ocultarla
     * justo al aparecer el rostro. */
    const val OPENNESS_WARMUP_SAMPLES = 15

    /**
     * Umbrales ABSOLUTOS de ojo cerrado sobre el blendshape `eyeBlink`
     * (0 = abierto, 1 = cerrado) — ver [OpennessTracker.updateFromBlendshape].
     *
     * Con blendshapes NO se usa la línea base relativa de arriba: esa base se
     * aprende de lo que se ve, y en una sesión de extensiones la clienta pasa
     * casi todo el tiempo con los ojos CERRADOS. Si el rostro aparece ya con
     * los ojos cerrados la base aprende el ojo cerrado como "normal", y si
     * los abrió al principio la base decae (~1.5 %/s) hasta alcanzar el ojo
     * cerrado en un par de minutos. En los dos casos el ojo cerrado terminaba
     * leyéndose como abierto y la pestaña no se volcaba. `eyeBlink` ya sale
     * normalizado por el modelo, así que un umbral fijo sirve para cualquier
     * forma de ojo.
     *
     * Dos umbrales = histéresis: hace falta pasar [EYE_BLINK_CLOSED_ABOVE]
     * para cerrar y bajar de [EYE_BLINK_OPEN_BELOW] para volver a abrir.
     *
     * CALIBRACIÓN EN DISPOSITIVO: si un ojo cerrado no vuelca la pestaña,
     * BAJAR [EYE_BLINK_CLOSED_ABOVE]; si mirar hacia abajo con el ojo abierto
     * ya la vuelca (eyeBlink sube un poco al bajar la mirada), SUBIRLO.
     */
    const val EYE_BLINK_CLOSED_ABOVE = 0.50f
    const val EYE_BLINK_OPEN_BELOW = 0.30f

    /** Alto/ancho geométrico del ojo (corregido por escorzo) que confirma el
     * cierre de `eyeBlink` — ver [OpennessTracker.updateFromBlendshape].
     * Medido 2026-11-05: abierto 0.22-0.37 (mirando abajo 0.24-0.27),
     * cerrado 0.10-0.145. BAJAR [EYE_GEO_OPEN_RATIO] si un ojo rasgado abierto
     * vuelca la pestaña; SUBIRLO si un ojo cerrado no termina de volcarla. */
    const val EYE_GEO_OPEN_RATIO = 0.19f
    const val EYE_GEO_CLOSED_RATIO = 0.135f

    /** Fracción de `eyeLookDown` que se resta de `eyeBlink` de ese ojo: al mirar
     * hacia abajo el párpado baja y eyeBlink sube sin parpadeo real. SUBIR (0.7)
     * si aún se voltea al mirar abajo; BAJAR (0.3) si un ojo cerrado mirando
     * abajo ya no vuelca la pestaña. 0 = sin compensación.
     * En 0 desde 2026-11-05: con el ojo CERRADO eyeLookDown también sube
     * (0.6-0.75) y la resta hacía leer abierto un ojo cerrado. La confusión
     * con mirar abajo la resuelve ahora [EYE_GEO_OPEN_RATIO]. */
    const val EYE_LOOKDOWN_BLINK_COMPENSATION = 0f

    // ── Seguimiento a tasa de pantalla (ver PoseFollower) ───────────────

    /**
     * Constante de tiempo del seguidor de pose por vsync, en nanosegundos.
     *
     * Cada resultado de MediaPipe cambia la base de la predicción de
     * [PoseInterpolator], y ese cambio llega al nodo como un escalón ~25
     * veces por segundo — la pestaña avanza suave y da un tironcito por
     * muestra. Este tau reparte cada corrección en el tiempo: con 35 ms, una
     * corrección queda ~63% aplicada en el primer intervalo de MediaPipe y
     * prácticamente completa en dos, o sea que se disuelve dentro del mismo
     * intervalo en que llegó — no arrastra.
     *
     * NO agrega latencia neta: el retardo de grupo de un pasabajos de primer
     * orden es ≈ tau, y se compensa pidiéndole al interpolador la pose de
     * `ahora + latencia + tau` (ver [LashRenderer.writeInterpolatedPose]).
     *
     * CALIBRACIÓN: si todavía se ven tironcitos al mover la cabeza, SUBIR;
     * si la pestaña se siente "blanda"/con goma al frenar, BAJAR. `0L` lo
     * desactiva por completo (comportamiento anterior: escribe la predicción
     * cruda), rollback de una línea.
     */
    const val POSE_FOLLOW_TAU_NANOS = 35_000_000L

    /**
     * Tope de la compensación del retardo del [EyeTrackingFilter] (ver
     * [EyeTrackingFilter.groupDelayNanos]).
     *
     * El retardo real llega a ~88 ms con el corte de reposo, pero predecir
     * tan lejos amplifica el ruido residual de los landmarks: el error de
     * extrapolación crece con el horizonte, y en reposo ese error ES el
     * temblor. 45 ms compensa el tramo que importa (el que queda cuando el
     * corte ya se abrió porque la persona se está moviendo) sin llevar el
     * horizonte a una zona donde el ruido se note.
     */
    const val FILTER_DELAY_COMPENSATION_MAX_NANOS = 45_000_000L

    /**
     * Ajuste fino manual del horizonte de predicción, en nanosegundos —
     * positivo adelanta la pestaña, negativo la atrasa.
     *
     * Existe porque queda un tramo del presupuesto que NO se puede calcular
     * desde acá: la latencia del camino de PREVIEW (sensor → PreviewView →
     * pantalla). Lo que la pestaña tiene que seguir no es la cara real, es la
     * cara TAL COMO SE VE en el preview, y esa superficie tiene su propio
     * retardo, distinto en cada dispositivo y no expuesto por CameraX. Los
     * demás tramos (MediaPipe, filtro, seguidor) sí se miden o se derivan;
     * este es el único que solo se puede ajustar mirando la pantalla.
     *
     * CALIBRACIÓN, moviendo la cabeza de lado a lado a velocidad media:
     *  - la pestaña va DETRÁS del ojo → subir de a 10 ms
     *  - la pestaña se ADELANTA al ojo → bajar (puede quedar negativo)
     * 0 = sin ajuste.
     */
    const val EXTRA_LATENCY_TRIM_NANOS = 0L

    /**
     * Latencia del camino de PREVIEW (sensor → PreviewView → pantalla), que
     * se RESTA del horizonte cuando se compensa la antigüedad previa al
     * envío (ver `measuredPreSubmitNanos` en [LashRenderer]).
     *
     * Por qué se resta: el horizonte ahora parte del instante de captura
     * del sensor, y adelantar hasta "ahora" pondría la pestaña donde está la
     * cara REAL — pero en pantalla se ve la cara del preview, que va este
     * tanto atrasada. Hay que caer sobre lo que se ve, no sobre la realidad.
     *
     * 30 ms es la estimación reportada en el Note 10+, NO una medición —
     * CameraX no la expone. CALIBRACIÓN: girando la cabeza a velocidad
     * media, si la pestaña se ADELANTA al ojo subir de a 10 ms; si va detrás,
     * bajar (antes de tocar [EXTRA_LATENCY_TRIM_NANOS]).
     */
    const val PREVIEW_PATH_LATENCY_NANOS = 30_000_000L

    /** Hueco entre vsyncs a partir del cual el seguidor salta a la pose
     * objetivo en vez de perseguirla: pestaña oculta por la puerta de
     * movimiento, app en background o jank grande. Perseguir desde una pose
     * de hace medio segundo se vería como la pestaña "volando" hasta el ojo,
     * que es justo lo contrario de lo que buscamos. */
    const val POSE_FOLLOW_MAX_GAP_NANOS = 250_000_000L

    // ── Puerta de movimiento (ver MotionGate) ───────────────────────────
    //
    // Mientras la cabeza se mueve rápido, la pestaña NO se dibuja: el desfase
    // que deja la latencia de MediaPipe (la parte que la predicción de
    // PoseInterpolator no alcanza a compensar) se ve como una pestaña
    // "flotando" al lado del ojo, y no hay predicción que lo arregle del
    // todo. Mejor no mostrarla hasta que esté puesta sobre la pestaña real.
    //
    // `false` deja el comportamiento anterior (siempre visible con rostro
    // presente) — rollback de una línea, mismo espíritu que
    // FACE_MESH_ENABLED / LASH_ANCHOR_FROM_FACE_MESH.
    //
    // APAGADO (2026-10-28): era la causa directa de "las pestañas
    // desaparecen cuando me muevo" — ocultar en movimiento es justo lo
    // contrario de un tracking tipo TikTok, que sigue dibujando mientras la
    // cabeza se mueve. El retraso que esta puerta tapaba lo atacan ahora el
    // One Euro con timestamp de captura (ver [EyeTrackingFilter.apply]) y la
    // predicción de [PoseInterpolator]. Si en dispositivo vuelve a verse la
    // pestaña flotando, poner en `true` y subir los umbrales de abajo.
    const val MOTION_GATE_ENABLED = false

    /**
     * Cuánto se sostiene la ÚLTIMA pose válida cuando MediaPipe deja de ver
     * el rostro, antes de ocultar la pestaña y borrar el estado de tracking
     * (ver [LashRenderer.onFaceLost]).
     *
     * MediaPipe pierde el rostro durante uno o dos frames sueltos con
     * bastante frecuencia — desenfoque por movimiento, una mano que pasa, un
     * ángulo extremo con la clienta acostada. Ocultar y resetear en ESE
     * frame hacía que la pestaña parpadeara y que, al volver, tuviera que
     * recalentar interpolador y apertura. ~200 ms (≈6 frames a 30 fps) tapa
     * esas pérdidas sueltas y sigue siendo lo bastante corto como para que,
     * si la cara se fue de verdad, la pestaña no quede flotando a la vista.
     */
    const val FACE_LOST_HOLD_NANOS = 200_000_000L

    /**
     * Constante de tiempo de [PoseFollower] mientras dura la RECUPERACIÓN
     * tras una retención (ver [LashRenderer.onFaceLost]). Reemplaza a
     * [POSE_FOLLOW_TAU_NANOS] durante [FACE_RECOVERY_BLEND_WINDOW_NANOS].
     *
     * Durante la retención la pestaña quedó en la última pose; si la cabeza
     * se siguió moviendo, al volver el rostro la diferencia es de golpe todo
     * lo recorrido en ese hueco. Con el τ normal (35 ms) eso se aplica en
     * ~2 frames de pantalla y se lee como un salto. 90 ms lo convierte en un
     * deslizamiento corto. Este τ extra NO se compensa con predicción (sería
     * predecir sobre una velocidad que todavía no se conoce), así que dura
     * solo la ventana de abajo.
     *
     * CALIBRACIÓN: si la recuperación todavía salta, SUBIR (120 ms); si se
     * siente que la pestaña "persigue" al ojo al volver, BAJAR.
     */
    const val FACE_RECOVERY_BLEND_TAU_NANOS = 90_000_000L

    /** Cuánto dura el τ de recuperación tras volver el rostro. ~2τ: para
     * entonces la corrección ya está ~90% aplicada. */
    const val FACE_RECOVERY_BLEND_WINDOW_NANOS = 180_000_000L

    /** Velocidad de traslación a la que se considera que la pestaña ya no
     * está confiablemente colocada, en ANCHOS DE MODELO por segundo (el
     * ancho del modelo es ~1.15× el ancho real del ojo, ver
     * [WIDTH_MULTIPLIER]). 2.0 ≈ recorrer dos ojos de ancho en un segundo:
     * girar la cara para mirar a un costado lo cruza, respirar o hablar no.
     *
     * CALIBRACIÓN EN DISPOSITIVO: si la pestaña se oculta demasiado (se va
     * con cualquier movimiento chico), SUBIR este valor; si todavía se ve
     * flotar durante el movimiento, BAJARLO. Los tres umbrales de abajo se
     * calibran igual y de a uno. */
    const val MOTION_GATE_POSITION_HIDE_SPANS_PER_SEC = 2.0f

    /** Equivalente angular del anterior: grados por segundo de la
     * orientación del ojo. 55°/s es un giro de cabeza claro; el micro-cabeceo
     * de estar sentada frente a la cámara queda muy por debajo. */
    const val MOTION_GATE_ROTATION_HIDE_DEG_PER_SEC = 55f

    /** Equivalente en profundidad: fracción de cambio de escala por segundo
     * (la escala es proporcional al ancho del ojo, así que esto es
     * "acercarse/alejarse de la cámara"). 0.9 = el ojo cambiando de tamaño
     * un 90% en un segundo. */
    const val MOTION_GATE_SCALE_HIDE_FRACTION_PER_SEC = 0.9f

    /** Umbral de REAPARICIÓN, como fracción del de ocultado (histéresis).
     * Con un solo umbral, un movimiento sostenido justo en el límite haría
     * parpadear la pestaña varias veces por segundo. */
    const val MOTION_GATE_SHOW_SCORE_RATIO = 0.45f

    /** Cuánto tiene que sostenerse la calma antes de volver a dibujar. Cubre
     * el tiempo que tardan el suavizado y el interpolador en converger
     * después de un movimiento, para que la pestaña no reaparezca todavía
     * deslizándose hacia su lugar. 150 ms ≈ 4-5 resultados de MediaPipe. */
    const val MOTION_GATE_CALM_DWELL_NANOS = 150_000_000L

    /** Suavizado del score de movimiento: ataque rápido (ocultar tarde se
     * ve como pestaña flotando) y caída lenta (mostrar tarde no molesta). */
    const val MOTION_GATE_ATTACK = 0.8f
    const val MOTION_GATE_RELEASE = 0.3f

    /** Hueco entre muestras a partir del cual la diferencia contra la muestra
     * anterior ya no describe una velocidad real (app en background, rostro
     * perdido y redetectado): el gate se re-arranca cerrado en vez de
     * calcular una velocidad enorme espuria. */
    const val MOTION_GATE_MAX_SAMPLE_GAP_NANOS = 400_000_000L

    // ── Caída de la pestaña al cerrar el ojo (ver LidDropRotation) ──────

    /** Interruptor maestro. `false` deja el comportamiento anterior: con el
     * ojo cerrado la pestaña conserva la orientación de ojo abierto. */
    const val LASH_CLOSED_DROP_ENABLED = true

    /**
     * Cuánto gira la pestaña, en grados, entre el ojo completamente ABIERTO
     * (0°) y completamente CERRADO. El giro es alrededor del eje canto-a-canto
     * del ojo, con pivote en la RAÍZ de la pestaña.
     *
     * ## Por qué más de 90°
     *
     * Con el ojo abierto las fibras salen hacia ARRIBA (`LASH_FORWARD_TILT_DEGREES`
     * está en 0, así que el eje local +Y es directamente el "arriba" de la
     * cara). Con el ojo cerrado tienen que terminar apuntando hacia ABAJO y un
     * poco hacia adelante, que es como se ve una extensión en la foto clásica
     * de ojos cerrados. Ese recorrido pasa por "adelante" a los 90°: con un
     * ángulo menor, la pestaña se queda apuntando a la cámara —muy escorzada,
     * casi un punto de frente— en vez de terminar de caer. De ahí que el
     * valor útil esté por encima de 90 y no en 60-70 como sugeriría pensar
     * solo en cuánto rota el párpado.
     *
     * ## El ángulo decide si el arco se ve como "n" o como "u"
     *
     * El giro no mueve solo la DIRECCIÓN de las fibras: arrastra el arco
     * entero de la línea de pestañas. Un punto del arco que está a `h` por
     * encima de la cuerda canto-a-canto queda, tras girar θ, a `h·cos θ` en
     * pantalla — o sea que el alto del arco se escala por `cos θ`:
     *
     *  -  θ < 90°  → `cos θ` positivo: sigue siendo "n", solo más aplastada.
     *  -  θ = 90°  → arco plano, una línea, y las fibras de frente a la
     *                cámara (escorzadas casi a un punto).
     *  -  θ > 90°  → `cos θ` NEGATIVO: el arco se INVIERTE y se lee como "u",
     *                con las fibras cayendo hacia abajo.
     *
     * Por eso 150 y no 100/130 como en las primeras versiones: a 100° el arco
     * queda casi plano (`cos 100 = -0.17`) y la pestaña apunta a la cámara —
     * el ojo se ve cerrado pero la pestaña no se ve caer. A 150° el arco
     * recupera el 87 % de su alto ya invertido (`cos 150 = -0.87`) y todavía
     * conserva medio paso hacia adelante (`sin 150 = 0.5`), así que cae sobre
     * el párpado en vez de clavarse en el pómulo: "u" con las fibras abajo.
     *
     * CALIBRACIÓN EN DISPOSITIVO, cerrando UN ojo despacio (el otro abierto
     * sirve de referencia, cada ojo se gira por separado):
     *  - con el ojo cerrado el arco sigue leyéndose como "n", o la pestaña se
     *    queda a medio camino apuntando al frente → SUBIR
     *  - la "u" queda tan cerrada que la pestaña se clava en el pómulo →
     *    BAJAR
     *  - gira para el lado EQUIVOCADO (se hunde en la cara en vez de caer
     *    hacia adelante) → poner el valor en NEGATIVO. El sentido se deduce
     *    por frame de la pose (ver [LidDropRotation]), pero si la convención
     *    de la normal en este dispositivo resultara ser la opuesta, esto lo
     *    invierte entero sin tocar la matemática.
     */
    const val LASH_CLOSED_DROP_DEGREES = 150f

    /**
     * Cuánto de la elevación del ancla sobre el centroide del párpado
     * ([LashStyleConfig.heightOffset]) SOBREVIVE con el ojo completamente
     * cerrado — ver el cálculo de `lift` en [EyeAnchorCalculator.compute].
     *
     * Esa elevación existe para subir el ancla desde el centroide del arco
     * del párpado superior hasta el borde donde nacen las fibras. Con el ojo
     * cerrado el arco COLAPSA sobre ese borde, así que la elevación ya no
     * corresponde a nada: mantenerla entera es lo que dejaba la pestaña
     * flotando a la altura del ojo abierto.
     *
     * No es 0 del todo porque las fibras nacen un pelo por encima de la
     * línea de landmarks del párpado; con 0 la raíz se ve mordida por el
     * borde. SUBIR si la pestaña sigue quedando despegada del ojo cerrado,
     * BAJAR si se hunde dentro del párpado.
     */
    const val LASH_CLOSED_ANCHOR_LIFT_FRACTION = 0.15f

    /**
     * Cuánto BAJA la pestaña (hacia la mejilla) cuando el ojo se cierra y se
     * vuelca, en puntos lógicos de pantalla (dp, la misma unidad que Flutter).
     * Se aplica en proporción al cierre, así que con el ojo abierto no mueve
     * nada. Se convierte a píxeles de la imagen de análisis en
     * [LashRenderer.onFaceResult] con la densidad de pantalla y el encuadre
     * FILL_CENTER, así que mide lo mismo en cualquier equipo.
     *
     * SUBIR si con el ojo cerrado la pestaña sigue quedando alta; BAJAR si
     * se despega del párpado hacia el pómulo. `0f` lo desactiva.
     */
    const val LASH_CLOSED_DOWN_SHIFT_DP = 0f

    /**
     * Ajuste fino que se SUMA a [LASH_CLOSED_DOWN_SHIFT_DP], en píxeles
     * FÍSICOS de pantalla (no dp) — pedido tras probar en dispositivo:
     * "bajarle 2 píxeles más" con el ojo cerrado. Mismo sentido y misma
     * proporción al cierre. `0f` vuelve a sólo los dp de arriba.
     *
     * 8 → 9 → 11 (2026-10-28): tres píxeles más de traslape en total, para
     * que la base de la pestaña asiente sobre la línea del párpado cerrado.
     * Se mueve sobre el plano de la cara (hacia la mejilla), no en
     * profundidad, así que no la mete dentro de la geometría del rostro; con
     * el ojo abierto no cambia nada. Desde el mismo cambio se aplica en cada
     * vsync con el cierre suavizado, no dentro del ancla — ver
     * `LashRenderer.applyClosedDownShift` (`closed_shift` en perf_flags).
     */
    // The measured closed-lid contour already locates the attachment line.
    // A further cheekward shift separates the band from that measured line.
    const val LASH_CLOSED_DOWN_SHIFT_EXTRA_PX = 0f

    /**
     * Ganancia de la CURVA DE RESPUESTA del giro: con cuánto cierre medido
     * la pestaña ya está completamente volcada. `1` = lineal (el giro llega
     * al máximo solo con el cierre máximo); `1.5` = ya está entera abajo
     * con el ojo al 67 % cerrado.
     *
     * ## Por qué no lineal
     *
     * El cierre que mide [OpennessTracker] rara vez llega a 1: los
     * blendshapes de MediaPipe dan ~0.85-0.9 con el ojo bien cerrado, y la
     * normalización contra la línea base de la persona recorta todavía más.
     * Con respuesta lineal eso deja el giro a ~60-70 % justo cuando el ojo
     * YA se ve cerrado — y a esa altura la pestaña está cerca de los 90°,
     * o sea apuntando de frente a la cámara y escorzada casi a un punto:
     * la lectura de "se queda a medio camino".
     *
     * Además el volcado real del párpado no es lineal con la abertura: el
     * último tramo del cierre es el que más gira el borde.
     *
     * SUBIR si la pestaña todavía se queda corta con el ojo cerrado; BAJAR
     * si se vuelca de más con el ojo apenas entornado.
     */
    const val LASH_CLOSED_DROP_GAIN = 1.5f

    /**
     * Compensa el arco de la BANDA DE RAÍCES mientras el abanico gira — ver
     * [LidDropRotation.bandCompensation].
     *
     * [LASH_CLOSED_DROP_DEGREES] vuelca el nodo ENTERO, así que invierte no
     * solo la dirección de las fibras (que es lo que se quiere) sino también
     * el arco de la línea donde nacen, que deja de seguir el borde del
     * párpado. Con esto activo, la malla se dobla con el desvío dividido por
     * `cos θ`, de manera que tras el giro la banda vuelve a caer sobre el
     * párpado y lo único que queda volcado son las fibras.
     *
     * `false` deja el comportamiento anterior (banda y fibras giran juntas).
     */
    const val LASH_CLOSED_BAND_COMPENSATION_ENABLED = true

    /**
     * Tope de esa compensación. Cerca de θ=90° la banda queda de canto a la
     * cámara (`cos θ` → 0) y el factor `1/cos θ` se dispararía, doblando la
     * malla hasta romperla por un instante en el que, de todos modos, el
     * arco no se ve. Se recorta acá.
     */
    const val LASH_CLOSED_BAND_COMPENSATION_MAX = 2.5f

    /**
     * Cuánto se APLANA el arco de la banda de raíces con el ojo del todo
     * cerrado, como fracción del arco de ojo abierto (`1` = no se aplana).
     *
     * Con el ojo cerrado, la curva que se usa para doblar es la CONGELADA
     * del ojo abierto (la viva, medida sobre un párpado plegado, es ruido —
     * ver [LidShape]). Pero el borde de un párpado cerrado es más recto que
     * el de uno abierto: se acerca a la cuerda canto-a-canto. Sin esto, la
     * banda dibuja sobre el ojo cerrado el arco pronunciado que tenía
     * abierto, y por eso la forma no termina de coincidir.
     *
     * BAJAR si con el ojo cerrado la línea de la raíz sigue viéndose
     * demasiado arqueada; SUBIR si queda demasiado recta y artíficial.
     */
    const val LASH_CLOSED_BAND_FLATTEN = 0.55f

    // ── Congelado de forma por parpadeo (ver OpennessTracker/LidShape) ──
    // Los dos valores están en apertura NORMALIZADA: 0 = cerrado
    // (OPENNESS_CLOSED_FRACTION de la base de la persona), 1 = abierto
    // (OPENNESS_OPEN_FRACTION o más). Un ojo en reposo se clampea a 1.
    //
    // Son DOS umbrales y no uno (histéresis) porque con uno solo el estado
    // oscilaba frame a frame en la frontera — el `hideSlot -> OCULTO` /
    // `-> VISIBLE` alternando cada decenas de milisegundos que ya se vio en
    // logcat.
    //
    // Ninguno de los dos decide si la pestaña se VE: con el ojo cerrado se
    // sigue dibujando (ver LashRenderer.applyTransform).

    /** Por debajo de esto se deja de confiar en la geometría del párpado y
     * se congela la forma ([LidShapeHold]).
     *
     * BAJADO de 0.75 a 0.25 (2026-09-04): con 0.75 la forma se congelaba a
     * ~52% de apertura, o sea durante el USO NORMAL — mirando el teléfono
     * desde abajo, con los párpados algo caídos, la pestaña dejaba de
     * adaptarse al párpado (reportado en dispositivo). Congelar es para el
     * PARPADEO, que lleva la apertura casi a cero en 2-3 frames; una mirada
     * entrecerrada no es un parpadeo y ahí la pestaña tiene que seguir
     * ajustándose. Con 0.25 hace falta bajar a ~37% de la apertura normal de
     * la persona, cosa que fuera de un parpadeo real no pasa. */
    const val SHAPE_TRUST_DROP_BELOW = 0.25f

    /** Para volver a medir la forma en vivo hace falta superar este umbral,
     * con margen sobre el de arriba (histéresis). */
    const val SHAPE_TRUST_RESTORE_ABOVE = 0.45f

    // ── Iluminación mejorada para pestañas estéticas ────────────────────
    // Luz ambiente más intensa y cálida para que las pestañas se vean
    // bien iluminadas como en fotos de belleza profesionales.
    const val INDIRECT_LIGHT_INTENSITY = 35000f
    const val KEY_LIGHT_INTENSITY = 60000f
    val KEY_LIGHT_COLOR = Float3(1f, 0.95f, 0.88f)  // Blanco cálido
    // Luz casi frontal, ligeramente desde arriba — ilumina las pestañas
    // sin crear sombras duras que las oscurezcan.
    val KEY_LIGHT_DIRECTION = Float3(-0.1f, -0.5f, -0.85f)

    // ── Calidad de render ───────────────────────────────────────────────
    const val MSAA_SAMPLE_COUNT = 4

    // ── Doblado de pestaña según curva del párpado (LashMeshBender) ──────
    // Reconstruir la malla (List<Geometry.Vertex>, 17k-85k objetos según el
    // diseño) y subirla a GPU vía geometry.setVertices() es caro: hacerlo en
    // CADA resultado de MediaPipe (~30Hz+) causó un OutOfMemoryError real en
    // dispositivo (GC bloqueando 600-850ms seguidos — ver ESTADO_ACTUAL.md
    // sección 3.4). Este intervalo limita a cuántas veces por segundo como
    // MÁXIMO se permite recalcular el doblado, independiente de la
    // frecuencia real de MediaPipe — reduce la basura generada por segundo
    // en la misma proporción. 120ms ≈ 8.3 Hz: la curva del párpado cambia
    // lento respecto al movimiento de cabeza (que ya tiene su propio
    // suavizado/predicción vía PoseInterpolator, no depende de esto), así
    // que a esta tasa no debería notarse como "atrasado", solo menos fluido
    // que 60Hz. Si en dispositivo real esto SIGUE generando presión de GC
    // visible, subir este valor (menos Hz) antes de tocar el resto —
    // primera palanca de ajuste, no hace falta tocar LashMeshBender.
    // Subido de 120ms a 220ms (2026-07-29): con el doblado REACTIVADO en
    // dispositivo real (no solo el diagnóstico) apareció lag notorio — cada
    // recalculo reconstruye una List<Geometry.Vertex> de miles de objetos y
    // la sube a GPU vía setVertices() en el hilo principal; a 8.3Hz por CADA
    // ojo (hasta ~16.6 subidas/seg combinadas) eso satura el hilo principal.
    // ~4.5Hz por ojo sigue siendo imperceptible como "atraso" (la curva del
    // párpado cambia lento respecto al movimiento de cabeza, que tiene su
    // propio suavizado vía PoseInterpolator) pero reduce el trabajo de GPU
    // upload/GC a poco más de la mitad. Ver también EyeModelSlot.bendPending,
    // que evita que se seguya encolando trabajo si el hilo principal ya va
    // atrasado.
    //
    // SIN USO desde la reescritura de LashMeshBender a FloatBuffer directo +
    // VertexBuffer.setBufferAt in-place (ver LashMeshBender/EyeModelSlot):
    // ese throttle existía para acotar la TASA de asignaciones de heap
    // (Geometry.Vertex/Float3 por vértice + FloatBuffer.allocate() de
    // geometry.setVertices()), no la tasa de recálculo en sí — con cero
    // asignaciones por vértice, ya no hay presión de GC que limitar. Se deja
    // definida por su valor histórico/documental (todo el comentario de
    // arriba), no porque algo la siga leyendo.
    const val LASH_BEND_MIN_INTERVAL_NANOS = 220_000_000L

    // Multiplicador de intensidad del doblado (0 = recto, 1 = la curva
    // calculada tal cual).
    //
    // CORRECCIÓN 2026-08-02 (BEND_DIAG_3): el valor anterior (0.25f) se
    // había calibrado el 2026-07-29 para tapar una desviación "de magnitud
    // mayor a la que se ve bien en pantalla" — pero esa medición se hizo
    // CON el bug de desalineación de coordenadas todavía presente (ver
    // EyeAnchorCalculator.lashCurveAnchorOffsetPx / LashMeshBender): la
    // mayoría de los vértices se muestreaban fuera del rango real ajustado
    // por LashLineCurve.fit() y caían en la extrapolación LINEAL de borde,
    // no en la parábola — así que ese "hasta ~30% del ancho del modelo" no
    // era curvatura anatómica real, era el artefacto del bug. Con el origen
    // de la curva ya corregido (ajustada contra `lidCenter`, no contra el
    // ancla desplazada por NOSE_AVOID_SHIFT), 0.25f amortigua CUATRO VECES
    // una señal que ya no es la misma que cuando se calibró ese número — el
    // resultado es una curva casi invisible, que es justo el síntoma
    // reportado ("las pestañas no se arquean").
    //
    // Subido a 1.0f (sin amortiguar) como punto de partida para volver a
    // calibrar desde cero en dispositivo real. Para ajustar: mirar en
    // logcat (tag "LashRenderer") la línea `bendApply ... deviationSample=`
    // — es curve.deviationAt(0f) en píxeles de imagen, SIN aplicar todavía
    // `strength` ni la conversión a unidades del mesh. Si el arco se ve
    // MUY exagerado/inestable, bajar este número; si sigue plano, el
    // problema ya no está acá (revisar minLocalX/maxLocalX del log o el
    // riesgo de espejado de eje X documentado en LashMeshBender).
    //
    // Ajuste 2026-08-08 (calibración fina, con el envolvente en Z ya
    // confirmado funcionando): con 1.0f el ala exterior de Cat Eye seguía
    // con una leve tendencia a levantarse hacia la ceja en las puntas.
    // Bajado a 0.5f para amortiguar la parábola vertical (menos agresiva en
    // los extremos, donde `deviationAt` alcanza sus valores más altos) sin
    // aplanarla del todo — pendiente de confirmar en dispositivo, ver
    // sección 5.11.
    //
    // Subido de vuelta a 1.0f (2026-08-10, ver sección 6.1 del doc): pedido
    // explícito del usuario de que el modelo 3D tenga "esa misma silueta"
    // que los 8 puntos reales del párpado — con `strength < 1f`, el mesh
    // sigue solo una fracción de `LashLineCurve.deviationAt()`, así que NO
    // puede coincidir exactamente con la curva aunque esta ya interpole los
    // 8 puntos con precisión (6.1). El caso que motivó bajarlo a 0.5f era
    // específicamente la PUNTA del ala de Cat Eye, que cae FUERA de
    // `[minLocalX, maxLocalX]` (fuera del rango con datos reales) — ahí
    // sigue aplicando el falloff con smoothstep (ver `LashLineCurve`,
    // sección 5.6/5.8), que ya amortigua esa zona por separado de
    // `strength`; la sospecha era que la combinación de AMBOS mecanismos
    // amortiguando lo mismo era lo que sobre-corregía.
    //
    // REVERTIDO 2026-08-10 (confirmado en dispositivo real, Infinix X669,
    // misma sesión, con `LASH_DEFORMATION_ENABLED=false` como prueba de
    // aislamiento — sección 6.2): con el TRANSFORM solo (sin doblado), la
    // pestaña queda perfecta en los dos ojos — raíz y dirección correctas.
    // Al reactivar el doblado con `strength=1.0f` (uniforme, sin distinguir
    // zona), el ala se distorsionaba de nuevo. Bajado a `0.5f` (5.11) como
    // parche uniforme — amortiguaba TODO, incluida la zona con los 8 puntos
    // reales, donde el spline (6.1) no tiene ningún riesgo de overshoot.
    //
    // SEPARADO 2026-08-10 (sección 6.4): en vez de un único `strength`
    // uniforme, `LashMeshBender.bendInPlace()` ahora amortigua distinto
    // según la zona (ver [LashLineCurve.wingBlend]) — este valor vuelve a
    // `1.0f` porque SOLO se aplica dentro de `[minLocalX, maxLocalX]` (los 8
    // landmarks reales), donde es matemáticamente seguro (spline exacto,
    // monótono, sin overshoot). La amortiguación que antes hacía este valor
    // en el ala ahora vive en [LASH_BEND_WING_STRENGTH], por separado.
    const val LASH_BEND_STRENGTH = 1.0f

    // Fuerza en la extrapolación MÁS ALLÁ de los 8 puntos reales (ej. la
    // punta del ala de un Cat Eye, sección 6.4) — zona sin datos reales,
    // donde `strength=1.0` uniforme causó una distorsión confirmada en
    // dispositivo real (sección 6.3). Mismo valor que el `LASH_BEND_STRENGTH`
    // ya confirmado seguro en 5.11 — punto de partida conservador; subir
    // esto (no [LASH_BEND_STRENGTH]) si hace falta más fidelidad en el ala,
    // siempre confirmando en dispositivo real antes de dejarlo.
    const val LASH_BEND_WING_STRENGTH = 0.5f

    /**
     * Suavizado temporal (EMA) del doblado, en posición Y ya deformada —
     * NO de los coeficientes a/b/c de [LashLineCurve]. Diagnosticado en
     * dispositivo real (2026-07-31, logs `bendCheck`/`bendApply`): la curva
     * recalculada desde cero en cada resultado de MediaPipe saltaba fuerte
     * frame a frame (~1px a ~12px de desviación con el rostro quieto) — puro
     * ruido de landmarks amplificado por el ajuste cuadrático, sin filtrar
     * (a diferencia de posición/rotación/escala, que sí pasan por
     * [EyeTrackingFilter]). Visualmente esto se veía como que la pestaña
     * "no se adaptaba" al párpado — en realidad temblaba en vez de asentarse
     * en una curva estable. `1f` = sin suavizado (valor nuevo tal cual);
     * valores bajos = más estable pero más lento en alcanzar la forma real.
     */
    const val LASH_BEND_SMOOTHING = 0.3f

    // ── Envolvente de curvatura del párpado (LashLineCurve/LashMeshBender) ──
    //
    // Multiplicador sobre el ancho real ajustado (`maxLocalX - minLocalX`)
    // que define la distancia de transición en la que la pendiente del
    // borde decae a cero (ver `LashLineCurve.falloffDistancePx`) — antes
    // `0.5f` (la mitad del ancho ajustado).
    //
    // CORRECCIÓN 2026-08-08 (hipótesis, sin confirmar): reportado en
    // dispositivo real que el ala se despega hacia la comisura exterior en
    // estilos "wing" (Cat Eye) — la hipótesis era que la mayoría de esos
    // vértices caían fuera de `[minLocalX, maxLocalX]` y chocaban con la
    // meseta casi de inmediato. Subir el multiplicador a 1.75 alarga esa
    // zona de transición.
    //
    // REVERTIDO 2026-08-08 (mismo día, confirmado en dispositivo real,
    // Infinix X669): con 1.75 la pestaña se ve MUCHO peor que antes — la
    // punta sale disparada en diagonal hacia la ceja/frente en vez de
    // seguir el párpado, en ambos ojos por igual (capturado con `adb
    // screencap` + logcat en vivo). Causa más probable: `edgeSlope ×
    // falloffDist × 0.5` (el techo de la meseta en `deviationAt`, ver
    // `LashLineCurve`) crece proporcional a `falloffDist`, así que
    // multiplicar el ancho de la zona de transición por 3.5× (0.5→1.75)
    // también multiplica la meseta ~3.5× — con un `edgeSlope` no trivial en
    // el borde del rango fitteado (normal en un párpado real), eso es
    // suficiente para disparar la punta del ala muy por encima de donde
    // debería quedar. Vuelto a `0.5f` (el valor confirmado funcionando en
    // 5.5/5.6/5.7, antes de este experimento) hasta poder recalibrar con
    // captura en vivo en vez de a ciegas.
    const val LASH_CURVE_FALLOFF_WIDTH_MULTIPLIER = 0.5f

    // Fuerza de la envolvente en Z (profundidad) que hace que la pestaña
    // retroceda hacia adentro de la órbita a medida que se aleja del centro
    // del ojo, en vez de quedar plana frente a la cámara — ver
    // `LashMeshBender.bendInPlace()`. 0 = sin envolvente (Z intacto); 1 =
    // la aproximación cuadrática de una esfera de radio `eyeWidthPx/2` sin
    // amortiguar. Desde la sección 5.9 del doc (`LashStyleConfig`), este
    // valor es solo el DEFECTO de `LashStyleConfig.foxyLiftMultiplier` — el
    // knob real por-estilo vive ahí, no acá.
    //
    // APAGADO 2026-08-08 (confirmado en dispositivo real, Infinix X669,
    // mismo día que se agregó): con `1.0f` la pestaña salía deformada en
    // ambos ojos — no fue posible aislar en el momento si el causante
    // principal era esto o `LASH_CURVE_FALLOFF_WIDTH_MULTIPLIER` (ver esa
    // constante, también revertida el mismo día), así que se apagaron los
    // DOS efectos nuevos a la vez para volver al último estado confirmado
    // bueno (5.1-5.7) en vez de seguir ajustando a ciegas sin poder ver el
    // resultado en tiempo real. `radiusPx = eyeWidthPx × fracción` acota el
    // PIXEL crudo, pero convertido a unidades locales del mesh
    // (`× meshUnitsPerPixel`) puede seguir siendo grande respecto al propio
    // espesor en Z de un mesh de pestaña (una tarjeta casi plana) — sospecha
    // sin confirmar todavía, pendiente de aislar con captura en vivo antes
    // de reactivar. `0f` = comportamiento idéntico a antes de la sección 5.8
    // (solo shear en Y, sin envolvente en Z).
    const val LASH_BEND_DEPTH_DROP_STRENGTH = 0.0f

    // ── Diagnóstico: aislar TRANSFORM de DEFORMACIÓN ──────────────────────
    // `false` desactiva el doblado de mesh (LashMeshBender) por completo —
    // el modelo se renderiza con su forma de fábrica, solo con
    // posición/rotación/escala (EyeTransformCalculator) aplicadas. Sirve
    // para confirmar, en dispositivo real, si un desalineamiento viene del
    // ANCLA/TRANSFORM (con esto en `false`, el mesh sin doblar debería
    // seguir naciendo en la línea del párpado) o del DOBLADO (si el mesh sin
    // doblar ya está bien ubicado pero se desvía al activar esto de nuevo).
    // `true` = comportamiento normal en producción.
    //
    // REESCRITO Y REACTIVADO: LashMeshBender ya no asigna Geometry.Vertex/
    // Float3 por vértice ni pasa por geometry.setVertices() (que
    // internamente hacía FloatBuffer.allocate() + recálculo de AABB en cada
    // llamada) — usa FloatBuffer directo preasignado +
    // VertexBuffer.setBufferAt() in-place, el mismo patrón que
    // FaceMeshRenderer (Fase 1). El OOM original venía de esas asignaciones
    // a ~30Hz sin límite, no de recalcular el doblado en sí — con cero
    // asignaciones por vértice, ya no hace falta el throttle de
    // LASH_BEND_MIN_INTERVAL_NANOS (ver esa constante, ya sin uso). También
    // recalcula TANGENTS por frame (ver LashMeshBender.computeRestTangents),
    // agregado tras confirmar en dispositivo que dejar la normal estática
    // se veía como una línea negra dura junto a la pestaña.
    // TEST DE AISLAMIENTO TEMPORAL (a pedido, no permanente): con esto en
    // `false`, la línea negra de la base debería seguir apareciendo IGUAL
    // (predicción, ver historial de conversación: se reportó por primera vez
    // con el doblado ya apagado, junto con el fix de rootLocalY) — si es así,
    // confirma que el doblado/tangentes NO la causaron. Revertir a `true`
    // después de esta prueba puntual.
    const val LASH_DEFORMATION_ENABLED = true

    // Piso de color por vértice (ver RawMesh.withColorFloor) — el COLOR_0
    // del .glb trae un degradado raíz→punta intencional del artista
    // (raíz≈0.03 casi negro puro, punta≈0.14, medido en cateyeleft.glb).
    // Con la raíz ahora anclada exactamente en el borde del párpado, ese
    // extremo casi-negro-sólido se leía como una línea dura en dispositivo
    // real. 0.08f es un primer valor sin confirmar todavía — mismo criterio
    // que cualquier constante nueva de este proyecto: ajustar según lo que
    // se vea, no asumir que es el correcto. Subir (más cerca de 0.14) si
    // sigue viéndose como línea; bajar (más cerca de 0.03) si la pestaña
    // queda demasiado clara/plana.
    const val LASH_COLOR_FLOOR = 0.08f

    // ── Suavizado de los puntos del párpado (ver UpperLidFilter) ───────
    /**
     * One Euro sobre la FORMA local de los 7 puntos del párpado, normalizada
     * a un ancho de ojo de 46 px (UpperLidFilter). Traslación, giro y escala
     * se reconstruyen con el marco actual y no entran en este suavizado.
     * Beta responde a deformación local; ya no al movimiento de la cabeza.
     * NO reusar los parámetros de pose, que operan en unidades de mundo.
     *
     * SIN CALIBRAR EN DISPOSITIVO — son un punto de partida derivado de esas
     * magnitudes, no valores medidos. Si la pestaña "arrastra" la forma al
     * parpadear, SUBIR `LID_POINT_BETA`; si sigue vibrando quieta, BAJAR
     * `LID_POINT_MIN_CUTOFF`.
     */
    const val LID_POINT_MIN_CUTOFF = 1.5f
    const val LID_POINT_BETA = 0.03f

    /**
     * Luminancia de la PUNTA tras pasar la pestaña a negro neutro (ver
     * [RawMesh.toNeutralBlack]). La raíz queda proporcionalmente más oscura,
     * conservando el degradado.
     *
     * El `COLOR_0` original es cálido (punta R=0.151 G=0.096 B=0.066 en
     * `cateyeleft.glb`), o sea marrón oscuro — por eso la pestaña no se
     * leía negra. Esto neutraliza el tinte y baja el nivel.
     *
     * 0.04f ≈ negro con una variación de fibra apenas perceptible. Bajar
     * hacia 0f = negro absoluto (pero se pierde el relieve de fibra y
     * vuelve el riesgo de "mancha plana"); subir = más gris/visible.
     * La luminancia máxima del asset original era ≈ 0.106 para referencia.
     */
    const val LASH_BLACK_TIP_LUMINANCE = 0.04f

    /** Color de pestaña (ver [RawMesh.tinted]): fracción del color que
     * conserva la RAÍZ respecto de la punta. 1 = color plano; más bajo =
     * raíz más oscura, como la fibra negra aprobada. */
    const val LASH_TINT_ROOT_FACTOR = 0.55f

    /** Rugosidad de la fibra con brillo 0 (mate, la del .glb) y con brillo 1. */
    const val LASH_MATTE_ROUGHNESS = 0.82f
    const val LASH_GLOSSY_ROUGHNESS = 0.3f

    /** El negro aprobado del catálogo: con este color no se tiñe nada y la
     * pestaña se ve exactamente como siempre. */
    const val LASH_APPROVED_BLACK = "#111111"

    /**
     * Gira el modelo de pestañas 180° sobre su eje `right`. Ver
     * [EyePlaneCalculator] para por qué se niegan `up` y `normal` juntos y
     * nunca uno solo.
     *
     * CRITERIO (no es preferencia estética, es cómo funciona el producto
     * real): una pestaña postiza nace pegada en la línea de pestañas y las
     * fibras SUBEN desde ahí. Cualquier cambio a este flag tiene que
     * respetar eso — si el modelo se ve "arriba pero mirando hacia abajo",
     * el valor correcto es `false`.
     *
     * `false` = las fibras MIRAN HACIA ARRIBA desde la línea de pestañas
     *           (orientación pedida, y la que sale directa de la matriz de
     *           MediaPipe).
     * `true`  = volcadas: las fibras caen hacia abajo desde esa misma raíz.
     *
     * No mueve el nacimiento de la pestaña: el ancla sigue en el arco del
     * párpado superior (ver [HEIGHT_OFFSET], hoy 0f). Solo cambia hacia
     * dónde salen las fibras desde ahí.
     */
    const val FLIP_EYE_UP_AXIS = false

    // ── Malla facial de 468 puntos (Fase 1, ver FaceMeshRenderer) ─────────
    // Interruptor maestro: `false` no crea ni actualiza la malla — rollback
    // de una línea, mismo espíritu que LASH_DEFORMATION_ENABLED. El pipeline
    // de pestañas (LashRenderer/FaceRenderPipeline) es independiente de esto
    // en cualquier caso: no se ve afectado ni con esto en `true` ni en `false`.
    const val FACE_MESH_ENABLED = false

    // Signo de la profundidad relativa que entrega MediaPipe por landmark
    // (NormalizedLandmark.z()) al convertirla a Z de mundo en
    // FaceMeshRenderer.onFaceResult. SIN CONFIRMAR EN DISPOSITIVO — misma
    // situación que la convención row/column-major de EyePoseEstimator: si
    // en pantalla la malla se ve con la nariz HUNDIDA en vez de sobresaliendo
    // (cóncava en vez de convexa), cambiar a -1f.
    const val FACE_MESH_DEPTH_Z_SIGN = 1f

    // Color de depuración semitransparente (Fase 1: sin textura ni pestañas
    // ancladas todavía — solo para validar visualmente que la malla sigue la
    // cara). metallic=0/roughness=1/reflectance=0 en FaceMeshRenderer para
    // que el material PBR de SceneView se vea lo más plano/parejo posible sin
    // normales por vértice reales (esas llegan recién en una fase futura).
    const val FACE_MESH_DEBUG_COLOR_R = 0.15f
    const val FACE_MESH_DEBUG_COLOR_G = 0.85f
    const val FACE_MESH_DEBUG_COLOR_B = 1.0f
    const val FACE_MESH_DEBUG_COLOR_A = 0.35f

    // ── Anclaje de pestaña desde la malla facial (Fase 2) ─────────────────
    // `false` (default): EyePlaneCalculator + EyeTransformCalculator, tal
    // cual funcionan hoy — sin cambio de comportamiento. `true`: posición/
    // rotación/escala se derivan de MeshEyeTransformCalculator (3 landmarks
    // reales de la malla de 468 puntos por ojo) en vez de pose de cabeza +
    // residuo 2D. Rollback de una línea, mismo espíritu que
    // LASH_DEFORMATION_ENABLED/FACE_MESH_ENABLED — comparar A/B en
    // dispositivo cambiando solo esto.
    // REACTIVADO 2026-09-02 con MeshEyeTransformCalculator ya simplificado:
    // el ancla es directamente el promedio de los 8 puntos reales del párpado
    // superior (sin heightOffset ni nudges manuales encima), que era el
    // objetivo original de este sistema. Rollback de una línea a `false` si
    // hace falta volver al camino 2D+headPose.
    const val LASH_ANCHOR_FROM_FACE_MESH = false

    // ── Calibración temporal: malla vs. sistema viejo (tag "MESH_CALIB") ──
    // Ver FaceRenderPipeline.logMeshCalibration / MeshEyeTransformCalculator.
    // computeWithDebug. `true`: además del sistema activo (el que decide
    // LASH_ANCHOR_FROM_FACE_MESH), calcula y loguea EL OTRO sistema para el
    // mismo frame/ojo — compara posición/escala lado a lado en vez de
    // calibrar a ciegas por foto. Puramente diagnóstico: no participa en qué
    // transform se usa para renderizar. Apagar (rollback de una línea)
    // cuando termine esta ronda de calibración de LASH_ANCHOR_FROM_FACE_MESH.
    // Apagado 2026-09-02 junto con LASH_ANCHOR_FROM_FACE_MESH — sin el
    // sistema nuevo activo, esto solo agregaba trabajo por frame y ruido en
    // logcat. Volver a `true` solo si se retoma la calibración de la malla.
    const val MESH_CALIBRATION_LOGGING = false

    // Ajuste directo de altura del ancla del sistema nuevo (ver
    // MeshEyeTransformCalculator) — fracción de eyeWidthWorld que se resta
    // adicionalmente a lo largo de `up`, para bajar el ancla hacia la línea
    // real de pestañas. Confirmado en dispositivo (2026-09-01): con
    // heightOffset=0.12 (el término existente, indirecto, chico) el ancla
    // seguía quedando arriba de la línea real después de arreglar orientación
    // y altura por arco de 8 puntos — la corrección de raíz por sí sola no
    // alcanza a compensarlo. Valor inicial estimado a partir de las capturas
    // reales (el hueco visible es del orden de una fracción sustancial del
    // ancho del ojo) — MISMO patrón de calibración iterativa que
    // LATERAL_LASH_OFFSET (COLOCADO_PESTANAS sección 5.13): probar, ajustar
    // según lo que se vea, no una constante final.
    // REVERTIDO a 0f (2026-09-02): el 0.4f anterior fue un valor puesto a ojo,
    // sin captura que lo respaldara, y desplazaba el ancla ~40% del ancho del
    // ojo hacia abajo — aproximadamente una altura de ojo entera, lo que
    // hacía caer el abanico sobre el globo ocular en vez de nacer en la línea
    // del párpado. Confirmado contra una captura anotada por el usuario
    // (líneas rojas marcando dónde debe ir la raíz). Si hace falta un ajuste
    // fino de altura, calibrar desde 0f en pasos chicos (0.05f) confirmando
    // en dispositivo cada paso, como se hizo con LATERAL_LASH_OFFSET.
    const val MESH_ANCHOR_HEIGHT_NUDGE = 0.0f

    // ── Delineado (Fase 4) ──────────────────────────────────────────────
    // Interruptor maestro de LinerRenderer — mismo patrón que
    // FACE_MESH_ENABLED (guard temprano en attachSceneView/onFaceResult).
    // `false`: LinerRenderer nunca crea su nodo/ribbon ni recibe resultados
    // de MediaPipe — se aísla por completo del resto de la escena. Se
    // apagó para descartar el ribbon placeholder (opaco, plano, sin
    // textura, comparte LASH_DEFORMATION_ENABLED con LashMeshBender.
    // bendInPlace) como origen de la "línea negra recta y dura" reportada
    // en dispositivo — más consistente con ese síntoma que el mesh de
    // pestañas con fibras. Reactivar solo tras confirmar en dispositivo
    // que la línea desaparece con esto en `false`.
    const val ENABLE_EYELINER = false

    // Flag PROPIO, independiente de LASH_ANCHOR_FROM_FACE_MESH — el
    // anclaje-por-malla de pestañas todavía no se confirmó en dispositivo,
    // así que el delineado no debe heredar ese riesgo sin probar (ver plan
    // Fase 4). Mismo significado que su contraparte de pestañas: `false` =
    // EyePlaneCalculator+EyeTransformCalculator (2D+headPose, probado);
    // `true` = MeshEyeTransformCalculator (3 landmarks de la malla).
    const val EYELINER_ANCHOR_FROM_FACE_MESH = false

    // Color sólido placeholder del ribbon procedural de delineado (ver
    // LinerRibbonMesh/LinerRenderer) — no hay `.glb`/material de arte
    // todavía. Alpha=1 -> material OPACO (ver MaterialLoader.
    // createColorInstance): un delineado real no es translúcido como el
    // overlay de debug de la malla facial.
    const val LINER_PLACEHOLDER_COLOR_R = 0.08f
    const val LINER_PLACEHOLDER_COLOR_G = 0.06f
    const val LINER_PLACEHOLDER_COLOR_B = 0.05f
    const val LINER_PLACEHOLDER_COLOR_A = 1.0f
}
