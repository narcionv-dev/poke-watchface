package com.kkabi.pokewatchface.core

/** 워치페이스에 등장하는 포켓몬. 1세대(관동)와 2세대(성도)만 쓴다. */
data class Species(
    val id: String,
    val ko: String,
    val en: String,
    val gen: Int,
    /**
     * 스프라이트 48도트 캔버스에서 발바닥 줄(46) 위로 솟은 높이(도트).
     * 키 큰 포켓몬이 무대 위쪽에서 화면 밖으로 머리를 내밀지 않게 자리를 고를 때 쓴다.
     */
    val headDots: Int,
)

object SpeciesCatalog {
    val all: List<Species> = listOf(
        Species("pikachu", "피카츄", "Pikachu", 1, 21),
        Species("charmander", "파이리", "Charmander", 1, 20),
        Species("squirtle", "꼬부기", "Squirtle", 1, 18),
        Species("bulbasaur", "이상해씨", "Bulbasaur", 1, 20),
        Species("eevee", "이브이", "Eevee", 1, 19),
        Species("jigglypuff", "푸린", "Jigglypuff", 1, 21),
        Species("psyduck", "고라파덕", "Psyduck", 1, 22),
        Species("gengar", "팬텀", "Gengar", 1, 36),
        Species("snorlax", "잠만보", "Snorlax", 1, 41),
        Species("pidgey", "구구", "Pidgey", 1, 18),
        Species("charizard", "리자몽", "Charizard", 1, 40),
        Species("magikarp", "잉어킹", "Magikarp", 1, 25),
        Species("mewtwo", "뮤츠", "Mewtwo", 1, 43),
        Species("chikorita", "치코리타", "Chikorita", 2, 20),
        Species("cyndaquil", "브케인", "Cyndaquil", 2, 19),
        Species("totodile", "리아코", "Totodile", 2, 19),
        Species("togepi", "토게피", "Togepi", 2, 19),
        Species("marill", "마릴", "Marill", 2, 18),
        Species("mareep", "메리프", "Mareep", 2, 21),
        Species("furret", "꼬리선", "Furret", 2, 22),
        Species("pichu", "피츄", "Pichu", 2, 20),
        Species("heracross", "헤라크로스", "Heracross", 2, 41),
        Species("skarmory", "무장조", "Skarmory", 2, 39),
        Species("lugia", "루기아", "Lugia", 2, 41),
        // ── 50종 확장 (v1.3) — 1·2세대만 (#001~#251). 3세대 이후는 넣지 않는다.
        Species("meowth", "냐옹", "Meowth", 1, 22),
        Species("vulpix", "식스테일", "Vulpix", 1, 21),
        Species("arcanine", "윈디", "Arcanine", 1, 38),
        Species("slowpoke", "야돈", "Slowpoke", 1, 22),
        Species("lapras", "라프라스", "Lapras", 1, 37),
        Species("dragonite", "망나뇽", "Dragonite", 1, 41),
        Species("ditto", "메타몽", "Ditto", 1, 14),
        Species("vaporeon", "샤미드", "Vaporeon", 1, 31),
        Species("jolteon", "쥬피썬더", "Jolteon", 1, 32),
        Species("flareon", "부스터", "Flareon", 1, 34),
        Species("blastoise", "거북왕", "Blastoise", 1, 39),
        Species("venusaur", "이상해꽃", "Venusaur", 1, 40),
        Species("gyarados", "갸라도스", "Gyarados", 1, 41),
        Species("mew", "뮤", "Mew", 1, 26),
        Species("gastly", "고오스", "Gastly", 1, 22),
        Species("koffing", "또가스", "Koffing", 1, 27),
        Species("farfetchd", "파오리", "Farfetch'd", 1, 23),
        Species("typhlosion", "블레이범", "Typhlosion", 2, 26),
        Species("meganium", "메가니움", "Meganium", 2, 28),
        Species("feraligatr", "장크로다일", "Feraligatr", 2, 27),
        Species("espeon", "에브이", "Espeon", 2, 30),
        Species("umbreon", "블래키", "Umbreon", 2, 28),
        Species("wooper", "우파", "Wooper", 2, 18),
        Species("quagsire", "누오", "Quagsire", 2, 32),
        Species("ampharos", "전룡", "Ampharos", 2, 26),
        Species("scizor", "핫삼", "Scizor", 2, 36),
        Species("corsola", "코리갑", "Corsola", 2, 21),
        Species("celebi", "세레비", "Celebi", 2, 19),
        // 칠색조(46x49)는 48x45 본문 한계를 넘어 리사이즈 없이는 못 넣는다 → 폴리곤2
        Species("porygon2", "폴리곤2", "Porygon2", 2, 28),
        Species("tyranitar", "마기라스", "Tyranitar", 2, 39),
    )

    val gen1: List<Species> = all.filter { it.gen == 1 }
    val gen2: List<Species> = all.filter { it.gen == 2 }

    fun of(gen: Int): List<Species> = all.filter { it.gen == gen }
    fun byId(id: String): Species? = all.firstOrNull { it.id == id }
}
