package com.kkabi.pokewatchface.core

/** 워치페이스에 등장하는 포켓몬. 1세대(관동)와 2세대(성도)만 쓴다. */
data class Species(
    val id: String,
    val ko: String,
    val en: String,
    val gen: Int,
)

object SpeciesCatalog {
    val all: List<Species> = listOf(
        Species("pikachu", "피카츄", "Pikachu", 1),
        Species("charmander", "파이리", "Charmander", 1),
        Species("squirtle", "꼬부기", "Squirtle", 1),
        Species("bulbasaur", "이상해씨", "Bulbasaur", 1),
        Species("eevee", "이브이", "Eevee", 1),
        Species("jigglypuff", "푸린", "Jigglypuff", 1),
        Species("psyduck", "고라파덕", "Psyduck", 1),
        Species("gengar", "팬텀", "Gengar", 1),
        Species("snorlax", "잠만보", "Snorlax", 1),
        Species("pidgey", "구구", "Pidgey", 1),
        Species("charizard", "리자몽", "Charizard", 1),
        Species("magikarp", "잉어킹", "Magikarp", 1),
        Species("mewtwo", "뮤츠", "Mewtwo", 1),
        Species("chikorita", "치코리타", "Chikorita", 2),
        Species("cyndaquil", "브케인", "Cyndaquil", 2),
        Species("totodile", "리아코", "Totodile", 2),
        Species("togepi", "토게피", "Togepi", 2),
        Species("marill", "마릴", "Marill", 2),
        Species("mareep", "메리프", "Mareep", 2),
        Species("furret", "꼬리선", "Furret", 2),
        Species("pichu", "피츄", "Pichu", 2),
        Species("heracross", "헤라크로스", "Heracross", 2),
        Species("skarmory", "무장조", "Skarmory", 2),
        Species("lugia", "루기아", "Lugia", 2),
    )

    val gen1: List<Species> = all.filter { it.gen == 1 }
    val gen2: List<Species> = all.filter { it.gen == 2 }

    fun of(gen: Int): List<Species> = all.filter { it.gen == gen }
    fun byId(id: String): Species? = all.firstOrNull { it.id == id }
}
