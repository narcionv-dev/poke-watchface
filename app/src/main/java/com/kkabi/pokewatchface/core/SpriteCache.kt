package com.kkabi.pokewatchface.core

/**
 * 스프라이트 비트맵을 무대에 필요한 만큼만 들고 있는 작은 캐시.
 *
 * 50종 이상으로 늘어나도 앱이 시작할 때 전체 스프라이트를 메모리에 올리지 않도록
 *  - 쓰는 순간에만 [loader]로 읽어 오고 (온디맨드)
 *  - 무대에서 빠진 종의 항목은 [retainIfChanged]에서 [releaser]로 즉시 해제하고
 *  - 그래도 상한([maxEntries])을 넘으면 가장 오래 안 쓴 것부터 버린다 (LRU).
 *
 * 안드로이드는 Bitmap(+recycle), 미리보기는 BufferedImage, 테스트는 가짜 객체를
 * 같은 코드로 다룰 수 있게 타입을 열어 두었다.
 */
class SpriteCache<T>(
    private val maxEntries: Int,
    private val loader: (String) -> T?,
    private val releaser: (T) -> Unit = {},
) {
    /** 접근 순서 LRU — 마지막에 쓴 것이 뒤로 간다. */
    private val entries = LinkedHashMap<String, T>(16, 0.75f, true)
    private var retainedVersion = -1

    /**
     * 상한을 넘어 밀려난 비트맵. 그리는 도중에 [releaser]를 부르면 그 프레임에
     * 화면으로 올라가던 비트맵이 해제될 수 있으므로, 프레임 경계([releaseEvicted])까지
     * 들고 있다가 한꺼번에 해제한다.
     */
    private val evicted = ArrayList<T>(4)

    /** 지금 메모리에 들고 있는 장수 */
    val size: Int get() = entries.size

    /** 지금까지 읽어 온 횟수 (검증용) */
    var loadCount = 0
        private set

    /** 지금까지 해제한 횟수 (검증용) */
    var releaseCount = 0
        private set

    fun peek(key: String): T? = entries[key]

    /** 없으면 그때 읽어 온다. */
    fun get(key: String): T? {
        entries[key]?.let { return it }
        val value = loader(key) ?: return null
        entries[key] = value
        loadCount++
        trimToLimit()
        return value
    }

    /**
     * 무리 구성이 바뀔 때([version]) 한 번만, 무대에 남는 종 외의 비트맵을 해제한다.
     * 매 프레임 불러도 version이 같으면 아무 일도 하지 않는다.
     */
    fun retainIfChanged(version: Int, speciesIds: Set<String>) {
        if (version == retainedVersion) return
        retainedVersion = version
        val it = entries.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.key.substringBefore('_') !in speciesIds) {
                // 이 자리는 프레임 경계(그리기 전)라 바로 해제해도 안전하다
                releaser(e.value)
                releaseCount++
                it.remove()
            }
        }
    }

    /** 화면 크기가 바뀌어 무대를 새로 만들 때 — 다음 retain에서 한 번 더 훑게 한다. */
    fun forgetRetain() {
        retainedVersion = -1
    }

    /**
     * [get]이 상한을 넘겨 캐시에서 밀어낸 비트맵을 실제로 해제한다.
     * 그리기를 시작하기 전(프레임 경계)에 부른다 — 렌더 중에는 절대 해제하지 않는다.
     */
    fun releaseEvicted() {
        if (evicted.isEmpty()) return
        evicted.forEach {
            releaser(it)
            releaseCount++
        }
        evicted.clear()
    }

    /** 서비스가 끝날 때 전부 해제한다. */
    fun releaseAll() {
        evicted.clear()
        entries.values.forEach {
            releaser(it)
            releaseCount++
        }
        entries.clear()
        retainedVersion = -1
    }

    /** 상한을 넘은 항목은 캐시에서만 빼 두고, 실제 해제는 [releaseEvicted]로 미룬다. */
    private fun trimToLimit() {
        while (entries.size > maxEntries) {
            val eldest = entries.entries.iterator().next()
            evicted += eldest.value
            entries.remove(eldest.key)
        }
    }
}
