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
    )

    val gen1: List<Species> = all.filter { it.gen == 1 }
    val gen2: List<Species> = all.filter { it.gen == 2 }

    fun of(gen: Int): List<Species> = all.filter { it.gen == gen }
    fun byId(id: String): Species? = all.firstOrNull { it.id == id }
}
