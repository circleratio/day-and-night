// Preset locations: name -> (latitude, longitude) in degrees.
// Kept in step with the desktop and web versions by the tests.
package io.github.circleratio.daynight.model

const val DEFAULT_CITY = "東京"

val CITIES: Map<String, Pair<Double, Double>> = linkedMapOf(
    "東京" to (35.68 to 139.77),
    "札幌" to (43.06 to 141.35),
    "大阪" to (34.69 to 135.5),
    "那覇" to (26.21 to 127.68),
    "シンガポール" to (1.35 to 103.82),
    "キト" to (-0.18 to -78.47),
    "ナイロビ" to (-1.29 to 36.82),
    "ホノルル" to (21.31 to -157.86),
    "ニューヨーク" to (40.71 to -74.01),
    "ロンドン" to (51.51 to -0.13),
    "レイキャビク" to (64.15 to -21.94),
    "トロムソ" to (69.65 to 18.96),
    "ロングイェールビーン" to (78.22 to 15.65),
    "シドニー" to (-33.87 to 151.21),
    "ケープタウン" to (-33.92 to 18.42),
    "ウシュアイア" to (-54.8 to -68.3),
    "北極点" to (90.0 to 0.0),
    "南極点" to (-90.0 to 0.0),
)
