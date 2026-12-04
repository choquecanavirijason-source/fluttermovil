import 'dart:convert';
import 'dart:math' as math;
import 'dart:typed_data';
import 'lash_render_profile.dart';
import 'lash_options.dart';
import 'lash_curl.dart';

/// Nominal salon settings; visual scale is calibrated independently of mm.
class CatEyeRecipe {
  static const styleIds = [
    'cateye',
    'wispy',
    'catclassic',
    'foxyeye',
    'natural',
    'dolleye',
    'squirrel',
    'kitten',
    'wetlook',
    'anime',
    'kimk',
  ];
  final int length, technique, thickness, style;
  final LashRenderProfile? profile;
  final ResolvedLashOptions? options;
  final String? catalogStyleKey;
  final int catalogRevision;

  /// Curvatura elegida; `null` = la del estilo (ver [effectiveCurl]).
  final LashCurl? curlShape;

  /// Id del catálogo de la curvatura elegida (`null` = curva del estilo).
  final int? curlId;

  /// Nivel de intensidad elegido en el probador: 0 suave, 1 normal (la del
  /// estilo), 2 intenso. Ver [fillFactors].
  final int fillLevel;
  const CatEyeRecipe({
    this.length = 1,
    this.technique = 0,
    this.thickness = 3,
    this.style = 0,
    this.profile,
    this.options,
    this.catalogStyleKey,
    this.catalogRevision = 0,
    this.curlShape,
    this.curlId,
    this.fillLevel = 1,
  });

  /// Factor de cada nivel de intensidad sobre la del estilo.
  static const fillFactors = [.75, 1.0, 1.35];

  /// Nombres de los niveles para el probador.
  static const fillLevelNames = ['Suave', 'Normal', 'Intenso'];

  /// Curva con la que se genera la fibra.
  LashCurl get effectiveCurl => curlShape ?? LashCurl.fromStyleCurl(curl);
  String get styleId => styleIds[style];
  String get key {
    if (catalogStyleKey == null &&
        profile == null &&
        options == null &&
        curlShape == null &&
        fillLevel == 1) {
      return '${styleId}_${style == 0 ? 'v1' : 'v2'}${_geometryTag}_${length}_${technique}_$thickness';
    }
    var hash = 0x811c9dc5;
    for (final byte in utf8.encode(
      jsonEncode({
        'profile': profile?.toJson(),
        'options': options?.toJson(),
        'curl': curlShape?.toParameters(),
        // Solo si cambia: los diseños de intensidad normal conservan su clave.
        if (fillLevel != 1) 'fill_level': fillLevel,
      }),
    )) {
      hash = ((hash ^ byte) * 0x01000193) & 0xffffffff;
    }
    final safe = (catalogStyleKey ?? styleId).replaceAll(
      RegExp('[^a-z0-9_-]'),
      '_',
    );
    return 'remote_${_geometryTag}_${safe}_${catalogRevision}_${hash.toRadixString(16)}_${length}_${technique}_$thickness';
  }

  Map<String, dynamic> toMap() => {
    'style': style,
    'resolved_options': options?.toJson(),
    'profile': profile?.toJson(),
    'catalog_key': catalogStyleKey,
    'catalog_revision': catalogRevision,
    'curl': curlShape?.toParameters(),
    'curl_id': curlId,
    'fill_level': fillLevel,
    'length': length,
    'technique': technique,
    'thickness': thickness,
  };
  factory CatEyeRecipe.fromMap(Map<String, dynamic> m) => CatEyeRecipe(
    style: m['style'] ?? 0,
    options: m['resolved_options'] == null
        ? null
        : ResolvedLashOptions.fromJson(
            Map<String, dynamic>.from(m['resolved_options'] as Map),
          ),
    profile: m['profile'] == null
        ? null
        : LashRenderProfile.fromJson(
            Map<String, dynamic>.from(m['profile'] as Map),
          ),
    catalogStyleKey: m['catalog_key'] as String?,
    catalogRevision: m['catalog_revision'] as int? ?? 0,
    curlShape: m['curl'] == null
        ? null
        : LashCurl.fromParameters(Map<String, dynamic>.from(m['curl'] as Map)),
    curlId: m['curl_id'] as int?,
    fillLevel: ((m['fill_level'] as int?) ?? 1).clamp(0, 2),
    length: m['length']!,
    technique: m['technique']!,
    thickness: m['thickness']!,
  );
  int get engineTechnique =>
      options?.technique.parameters['base_technique'] as int? ?? technique;

  /// Factor de población: las bandejas del salón son franjas densas y
  /// parejas; con las raíces de antes el modelo se veía ralo a su lado.
  static const densityBoost = 1.6;

  /// Tope de fibras por ojo (rendimiento: cada fibra son 44 vértices que se
  /// doblan en cada frame). Antes 240.
  static const maxFibersPerEye = 360;

  /// Vértices de cada fibra: 2 cintas cruzadas × (tramos + 1) × 2 lados.
  static const verticesPerFiber = 4 * (_curlSamples + 1);

  int get roots {
    final base =
        profile?.roots[engineTechnique] ??
        (style == 9
            ? [24, 36, 40, 32]
            : style == 8
            ? [36, 48, 40, 48]
            : [72, 48, 40, 56])[engineTechnique];
    final density =
        (options?.technique.parameters['density'] as num?)?.toDouble() ?? 1;
    final maxFan =
        options?.technique.parameters['fibers_per_group'] as int? ??
        [1, 3, 6, 3][engineTechnique];
    return (base * density * densityBoost * fillIntensity).round().clamp(
      8,
      math.min(180, maxFibersPerEye ~/ maxFan),
    );
  }

  /// Intensidad del relleno del estilo (1 = normal … 2 = más tupido y
  /// marcado): más grupos y fibras un poco más gruesas.
  double get fillIntensity =>
      (profile?.fill ?? 1) * fillFactors[fillLevel.clamp(0, 2)];

  double get curl =>
      profile?.curl ??
      [.58, .65, .55, .38, .48, .72, .62, .54, .52, .64, .61][style];
  double get fan =>
      profile?.fan ?? [9, 15, 9, 7, 10, 13, 10, 8, 8, 15, 12][style].toDouble();
  double get sweep =>
      profile?.sweep ??
      [20, 6, 12, 32, 3, 0, 10, 14, 8, 2, 12][style].toDouble();
  double lengthAt(double t, int root) {
    if (profile != null) return profile!.lengthAt(t, root);
    final arch = math.pow(math.sin(math.pi * t).clamp(0.0, 1.0), .8);
    return switch (style) {
      1 => (.29 + .24 * arch + .045 * t) * (root % 4 == 2 ? 1.42 : .92),
      2 => .30 + .27 * _smooth(t / .85) - .045 * _smooth((t - .9) / .1),
      3 => .24 + .47 * _smooth(t) - .025 * _smooth((t - .97) / .03),
      4 => .24 + .20 * arch + .025 * t,
      5 => .23 + .43 * math.pow(math.sin(math.pi * t).clamp(0.0, 1.0), .9),
      6 => .24 + .42 * _smooth(t / .72) - .30 * _smooth((t - .72) / .28),
      7 => .23 + .29 * _smooth(t / .80) - .09 * _smooth((t - .88) / .12),
      8 => (.25 + .28 * arch + .035 * t) * (root.isEven ? 1.03 : .93),
      9 => (.21 + .18 * arch) * (root.isEven ? 1.9 : .82),
      10 => (.27 + .23 * arch + .07 * t) * (root % 5 == 2 ? 1.6 : .94),
      _ => .26 + .40 * _smooth(t / .88) - .06 * _smooth((t - .94) / .06),
    };
  }

  int fanSize(int root) {
    final count = options?.technique.parameters['fibers_per_group'] as int?;
    final every = options?.technique.parameters['single_every'] as int? ?? 0;
    if (count != null) return every > 0 && root % every == 0 ? 1 : count;
    return switch (engineTechnique) {
      1 => 3,
      2 => 6,
      3 => root.isEven ? 1 : 3,
      _ => 1,
    };
  }

  int get fiberCount => List.generate(roots, fanSize).fold(0, (a, b) => a + b);
}

/// Versión de la geometría generada: entra en [CatEyeRecipe.key] para que
/// los .glb ya guardados en caché se regeneren al cambiar la receta.
/// g2: fibras irregulares (largo/ángulo) y curvas.
/// g3: curvatura paramétrica (LashCurl) y más densidad.
/// g4: fibras más finas, con forma de pelo y tono variable por fibra.
/// g5: forma del grupo (tallo, puntas unidas) y curva por nivel.
/// g6: sin franja visible en la raíz y lagrimal más corto y fino.
/// g7: fibras rectas (sin comba lateral) y menos dispersión de ángulo.
const _geometryTag = 'g7';

/// Ancho visual de la fibra a 0.15 mm (unidades del modelo; antes .028).
const _fiberWidthAt015 = .0168;

/// Perfil del ancho a lo largo de la fibra (s = 0 raíz … 1 punta): parejo
/// hasta el 60% y afinado suave hasta una punta fina.
double _hairTaper(double s) {
  if (s <= .6) return 1;
  final t = ((s - .6) / .4).clamp(0.0, 1.0);
  return .04 + .96 * (1 - t * t * (3 - 2 * t));
}

/// Tramos a lo largo de cada fibra (perfil de [LashCurl]).
const _curlSamples = 10;

double _smooth(double t) {
  t = t.clamp(0.0, 1.0);
  return t * t * (3 - 2 * t);
}

double _rootZ(double x) => -.12 - .18 * math.pow(x / 1.5, 2);

/// Crossed tapered ribbons with a common Y=0 attachment row. The renderer's
/// existing root binding supplies the measured lid contour for either camera.
Uint8List buildCatEyeGlb(CatEyeRecipe recipe, {required bool right}) {
  if (recipe.style < 0 ||
      recipe.style >= CatEyeRecipe.styleIds.length ||
      recipe.length < 0 ||
      (recipe.options == null && recipe.length > 2) ||
      recipe.technique < 0 ||
      (recipe.options == null && recipe.technique > 3) ||
      recipe.thickness < 0 ||
      (recipe.options == null && recipe.thickness > 3)) {
    throw ArgumentError('Invalid Cat Eye recipe');
  }
  final p = <List<double>>[],
      colors = <List<double>>[],
      uv = <List<double>>[],
      ix = <int>[];
  final rng = math.Random(1101 + recipe.style * 1101);
  final scale =
      (recipe.options?.length.parameters['scale'] as num?)?.toDouble() ??
      [.78, 1.0, 1.23][recipe.length];
  final diameter =
      (recipe.options?.thickness.parameters['diameter'] as num?)?.toDouble() ??
      [.05, .07, .10, .15][recipe.thickness];
  // Perfil de la curvatura (igual para todas las fibras del modelo).
  final curl = recipe.effectiveCurl.profile(_curlSamples);
  // Separación en altura (técnica): las fibras de un grupo se alternan en
  // dos niveles, una levantada y otra baja (pestañas en Y vistas de costado).
  final layerSplit =
      (recipe.options?.technique.parameters['layer_split'] as num?)
          ?.toDouble() ??
      0;
  double techniqueParam(String key) =>
      (recipe.options?.technique.parameters[key] as num?)?.toDouble() ?? 0;
  // Forma del grupo: tramo en que las fibras van juntas antes de abrirse
  // (tallo) y cuánto se vuelven a unir las puntas (laminado / húmedo).
  final stem = techniqueParam('stem');
  final tipMerge = techniqueParam('tip_merge');
  // Curvas combinadas: el nivel de arriba se curva más (o menos) que el de
  // abajo. Solo tiene sentido con separación en altura.
  final layerCurl = layerSplit > 0 ? techniqueParam('layer_curl') : 0.0;
  final effective = recipe.effectiveCurl;
  final upperCurl = layerCurl == 0
      ? curl
      : LashCurl(
          (effective.degrees + layerCurl).clamp(0.0, 150.0),
          effective.position,
          effective.sharpness,
        ).profile(_curlSamples);

  // Ala: la esquina externa se curva menos (outer_curl_drop). Las curvas se
  // guardan por grado redondeado para no recalcularlas por cada fibra.
  final outerDrop = recipe.profile?.outerCurlDrop ?? 0.0;
  final zoneCurls = <String, ({List<double> up, List<double> back})>{};
  ({List<double> up, List<double> back}) zoneCurl(double t, bool upper) {
    final base = upper ? upperCurl : curl;
    final drop = outerDrop * _smooth((t - .55) / .45);
    if (drop <= .001) return base;
    final degrees =
        ((upper ? (effective.degrees + layerCurl).clamp(0.0, 150.0) : effective.degrees) *
                (1 - drop))
            .toDouble();
    final key = '${upper ? 1 : 0}:${(degrees * 2).round()}';
    return zoneCurls.putIfAbsent(
      key,
      () => LashCurl(degrees, effective.position, effective.sharpness)
          .profile(_curlSamples),
    );
  }

  /// Apertura del grupo a lo largo de la fibra (0 juntas … 1 abiertas).
  double openAt(double s) {
    final rise = stem <= 0 ? 1.0 : _smooth((s - stem) / (stem * .8));
    return rise * (1 - tipMerge * _smooth((s - .55) / .45));
  }

  void fiber(
    double t,
    double length,
    double angle,
    double jitter, [
    double liftDeg = 0,
    double tone = 1,
    double groupOffset = 0,
    double widthScale = 1,
  ]) {
    final x = (.5 - t) * 3, z = _rootZ(x);
    final profile = zoneCurl(t, liftDeg > 0);
    final lift = liftDeg * math.pi / 180;
    final cosLift = math.cos(lift), sinLift = math.sin(lift);
    // Ancho visual: proporcional al diámetro (0.15 mm = 3× 0.05 mm). Antes
    // .028 a 0.15 mm (≈3× la proporción real largo/grosor): las fibras se
    // veían como cintas de plástico. No se lleva a la proporción real exacta
    // porque en el teléfono quedaría por debajo de un píxel.
    final width =
        _fiberWidthAt015 *
        diameter /
        .15 *
        (recipe.profile?.widthMultiplier ?? 1) *
        (1 + .2 * (recipe.fillIntensity - 1)) *
        widthScale;
    for (final crossed in [false, true]) {
      final start = p.length;
      for (var j = 0; j <= _curlSamples; j++) {
        final s = j / _curlSamples;
        // Dirección de la fibra: la del grupo más su apertura en este tramo.
        final theta = (angle + groupOffset * openAt(s)) * math.pi / 180;
        // La inclinación crece hacia la punta (+ s²): la fibra se curva en
        // vez de ser una recta, como una pestaña natural.
        // Recta de lado a lado (antes s^1.12 + .18·s² y una comba lateral:
        // las fibras se veían "dobladitas"). La punta queda donde estaba.
        final cx =
            x +
            math.sin(theta) * length * 1.18 * s +
            jitter * length * math.sin(math.pi * s);
        // Curvatura (ver LashCurl): sube en la dirección de nacimiento y se
        // dobla hacia el párpado (−Z; el motor proyecta la base hacia +Z).
        final y0 = math.cos(theta) * length * profile.up[j];
        final z0 = -length * profile.back[j];
        // Nivel: girar hacia −Z (más erguida tras la proyección del motor)
        // levanta la fibra; hacia +Z la baja.
        final cy = y0 * cosLift + z0 * sinLift;
        final cz = z + (-y0 * sinLift + z0 * cosLift);
        // Forma de pelo: ancho parejo en el primer tramo y afinado hacia la
        // punta (antes una cuña ancha en la raíz que fundía las raíces).
        final half = width * .5 * _hairTaper(s);
        // Tono con leve variación por fibra: se distinguen entre sí.
        final g = (.045 + .12 * math.pow(s, .7)) * tone;
        for (final side in [-1, 1]) {
          p.add([
            cx + (crossed ? 0 : side * half),
            cy,
            cz + (crossed ? side * half * .65 : 0),
          ]);
          colors.add([g, g, g, 1]);
          uv.add([s, (side + 1) / 2]);
        }
      }
      for (var j = 0; j < _curlSamples; j++) {
        final a = start + j * 2;
        ix.addAll([a, a + 1, a + 2, a + 1, a + 3, a + 2]);
      }
    }
  }

  for (var i = 0; i < recipe.roots; i++) {
    final t = i / (recipe.roots - 1);
    // Irregularidad natural (antes ±10% de largo y ±3°: se veía como un
    // peine, todas iguales y paralelas).
    final length =
        recipe.lengthAt(t, i) * scale * (.82 + .36 * rng.nextDouble());
    final angle =
        (.5 - t) * recipe.fan -
        recipe.sweep * _smooth((t - .35) / .65) +
        (rng.nextDouble() - .5) * 10;
    // Comba lateral mínima: fibras rectas, como las extensiones (antes .14).
    final jitter = (rng.nextDouble() - .5) * .03;
    final count = recipe.fanSize(i);
    // Lagrimal: como en un ojo real, las pestañas arrancan cortas y finas y
    // crecen hacia afuera (antes empezaban con el largo completo, en bloque).
    final inner = _smooth(t / .16);
    for (var f = 0; f < count; f++) {
      final spread = count == 1
          ? 0.0
          : (f / (count - 1) - .5) *
                (recipe.style == 8
                    ? 1.6
                    : recipe.style == 9
                    ? 5
                    : recipe.engineTechnique == 2
                    ? 16
                    : 10);
      final actualSpread = recipe.profile == null || count == 1
          ? spread
          : (f / (count - 1) - .5) *
                (recipe.engineTechnique == 2
                    ? recipe.profile!.megaFanSpread
                    : recipe.profile!.fanSpread);
      final customSpread =
          recipe.options?.technique.parameters['spread'] as num?;
      final resolvedSpread = customSpread == null || count == 1
          ? actualSpread
          : (f / (count - 1) - .5) * customSpread;
      // Mismo orden de sorteo que antes: los estilos sin forma de grupo
      // quedan idénticos.
      final fiberLength =
          length *
          (1 - .06 * resolvedSpread.abs() / 8) *
          (.9 + .2 * rng.nextDouble());
      final offset = resolvedSpread + (rng.nextDouble() - .5) * 5;
      fiber(
        t,
        fiberLength * (.45 + .55 * inner),
        angle,
        jitter,
        count > 1 && layerSplit > 0
            ? (f.isEven ? layerSplit / 2 : -layerSplit / 2)
            : 0,
        .82 + .36 * rng.nextDouble(),
        offset,
        .55 + .45 * inner,
      );
    }
  }
  final rail = p.length;
  for (var i = 0; i <= 96; i++) {
    final x = -1.5 + 3 * i / 96;
    for (final y in [0.0, .0045]) {
      p.add([x, y, _rootZ(x)]);
      colors.add([.045, .045, .045, 1]);
      uv.add([i / 96, y / .0045]);
    }
  }
  // El riel solo marca la fila de la raíz para el anclaje del motor; ya no se
  // dibuja (teñido se veía como una cinta pegada al párpado, y las
  // extensiones reales no tienen base). Sus vértices se conservan.
  assert(rail > 0);
  if (right) {
    for (final v in p) {
      v[0] = -v[0];
    }
    for (var i = 0; i < ix.length; i += 3) {
      final b = ix[i + 1];
      ix[i + 1] = ix[i + 2];
      ix[i + 2] = b;
    }
  }
  final normals = List.generate(p.length, (_) => [0.0, 0.0, 0.0]);
  for (var i = 0; i < ix.length; i += 3) {
    final a = p[ix[i]], b = p[ix[i + 1]], c = p[ix[i + 2]];
    final u = List.generate(3, (k) => b[k] - a[k]),
        v = List.generate(3, (k) => c[k] - a[k]);
    final n = [
      u[1] * v[2] - u[2] * v[1],
      u[2] * v[0] - u[0] * v[2],
      u[0] * v[1] - u[1] * v[0],
    ];
    for (var j = 0; j < 3; j++) {
      for (var k = 0; k < 3; k++) {
        normals[ix[i + j]][k] += n[k];
      }
    }
  }
  for (final n in normals) {
    final mag = math.sqrt(n.fold(0.0, (a, b) => a + b * b));
    if (mag > 0) {
      for (var k = 0; k < 3; k++) {
        n[k] /= mag;
      }
    } else {
      n[2] = 1;
    }
  }
  final bin = BytesBuilder(),
      views = <Map<String, dynamic>>[],
      accessors = <Map<String, dynamic>>[];
  int attribute(List<List<double>> values, String type, {bool bounds = false}) {
    final data = ByteData(values.length * values.first.length * 4);
    var offset = 0;
    for (final row in values) {
      for (final value in row) {
        data.setFloat32(offset, value, Endian.little);
        offset += 4;
      }
    }
    views.add({
      'buffer': 0,
      'byteOffset': bin.length,
      'byteLength': data.lengthInBytes,
      'target': 34962,
    });
    bin.add(data.buffer.asUint8List());
    accessors.add({
      'bufferView': views.length - 1,
      'componentType': 5126,
      'count': values.length,
      'type': type,
      if (bounds)
        'min': List.generate(
          3,
          (k) => values.map((v) => v[k]).reduce(math.min),
        ),
      if (bounds)
        'max': List.generate(
          3,
          (k) => values.map((v) => v[k]).reduce(math.max),
        ),
    });
    return accessors.length - 1;
  }

  final attrs = {
    'POSITION': attribute(p, 'VEC3', bounds: true),
    'NORMAL': attribute(normals, 'VEC3'),
    'COLOR_0': attribute(colors, 'VEC4'),
    'TEXCOORD_0': attribute(uv, 'VEC2'),
  };
  final ids = ByteData(ix.length * 2);
  for (var i = 0; i < ix.length; i++) {
    ids.setUint16(i * 2, ix[i], Endian.little);
  }
  views.add({
    'buffer': 0,
    'byteOffset': bin.length,
    'byteLength': ids.lengthInBytes,
    'target': 34963,
  });
  bin.add(ids.buffer.asUint8List());
  accessors.add({
    'bufferView': views.length - 1,
    'componentType': 5123,
    'count': ix.length,
    'type': 'SCALAR',
  });
  final doc = {
    'asset': {'version': '2.0', 'generator': 'elashes configurable Cat Eye v1'},
    'scene': 0,
    'scenes': [
      {
        'nodes': [0],
      },
    ],
    'nodes': [
      {'mesh': 0},
    ],
    'meshes': [
      {
        'primitives': [
          {
            'attributes': attrs,
            'indices': accessors.length - 1,
            'material': 0,
            'mode': 4,
          },
        ],
      },
    ],
    'materials': [
      {
        'doubleSided': true,
        'pbrMetallicRoughness': {
          'baseColorFactor': [1, 1, 1, 1],
          'metallicFactor': 0,
          'roughnessFactor': .82,
        },
      },
    ],
    'buffers': [
      {'byteLength': bin.length},
    ],
    'bufferViews': views,
    'accessors': accessors,
    'extras': {
      'recipe': recipe.key,
      'fibers': recipe.fiberCount,
      'rootAxis': 'Y=0',
    },
  };
  final json = utf8.encode(jsonEncode(doc));
  final paddedJson = [...json, ...List.filled((-json.length) % 4, 32)];
  final binary = bin.takeBytes();
  final padding = (-binary.length) % 4;
  final header = ByteData(20)
    ..setUint32(0, 0x46546c67, Endian.little)
    ..setUint32(4, 2, Endian.little)
    ..setUint32(
      8,
      28 + paddedJson.length + binary.length + padding,
      Endian.little,
    )
    ..setUint32(12, paddedJson.length, Endian.little)
    ..setUint32(16, 0x4e4f534a, Endian.little);
  final bh = ByteData(8)
    ..setUint32(0, binary.length + padding, Endian.little)
    ..setUint32(4, 0x004e4942, Endian.little);
  return (BytesBuilder()
        ..add(header.buffer.asUint8List())
        ..add(paddedJson)
        ..add(bh.buffer.asUint8List())
        ..add(binary)
        ..add(List.filled(padding, 0)))
      .takeBytes();
}
