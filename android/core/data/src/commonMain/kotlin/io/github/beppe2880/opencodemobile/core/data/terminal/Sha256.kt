package io.github.beppe2880.opencodemobile.core.data.terminal

/** SHA-256 of [bytes] in hexadecimal (FIPS 180-4), to recognize a downloaded file. */
internal fun sha256(bytes: ByteArray): String {
    val state = intArrayOf(
        0x6a09e667, 0xbb67ae85.toInt(), 0x3c6ef372, 0xa54ff53a.toInt(), 0x510e527f, 0x9b05688c.toInt(), 0x1f83d9ab, 0x5be0cd19,
    )
    // The message ends with a 1 bit, zeros and its length in bits.
    val whole = bytes.size / 64 * 64
    val tail = bytes.copyOfRange(whole, bytes.size).let { rest -> rest.copyOf(if (rest.size < 56) 64 else 128).also { it[rest.size] = 0x80.toByte() } }
    val bits = bytes.size * 8L
    for (i in 0 until 8) tail[tail.size - 1 - i] = (bits ushr (i * 8)).toByte()

    val words = IntArray(64)
    for (at in 0 until whole step 64) compress(state, words, bytes, at)
    for (at in tail.indices step 64) compress(state, words, tail, at)
    return state.joinToString("") { it.toUInt().toString(16).padStart(8, '0') }
}

private fun compress(state: IntArray, w: IntArray, block: ByteArray, at: Int) {
    for (i in 0 until 16) w[i] = (0 until 4).fold(0) { word, b -> (word shl 8) or (block[at + i * 4 + b].toInt() and 0xFF) }
    for (i in 16 until 64) {
        val a = w[i - 15]
        val b = w[i - 2]
        w[i] = w[i - 16] + w[i - 7] + (a.rotateRight(7) xor a.rotateRight(18) xor (a ushr 3)) +
            (b.rotateRight(17) xor b.rotateRight(19) xor (b ushr 10))
    }
    val s = state.copyOf()
    for (i in 0 until 64) {
        val e = s[4]
        val a = s[0]
        val first = s[7] + (e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)) + ((e and s[5]) xor (e.inv() and s[6])) + K[i] + w[i]
        val second = (a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)) + ((a and s[1]) xor (a and s[2]) xor (s[1] and s[2]))
        s.copyInto(s, 1, 0, 7)
        s[4] += first
        s[0] = first + second
    }
    for (i in state.indices) state[i] += s[i]
}

/** The first 32 bits of the fractional parts of the cube roots of the first 64 primes. */
private val K = (
    "428a2f98 71374491 b5c0fbcf e9b5dba5 3956c25b 59f111f1 923f82a4 ab1c5ed5 d807aa98 12835b01 243185be 550c7dc3 72be5d74 80deb1fe 9bdc06a7 c19bf174 " +
        "e49b69c1 efbe4786 0fc19dc6 240ca1cc 2de92c6f 4a7484aa 5cb0a9dc 76f988da 983e5152 a831c66d b00327c8 bf597fc7 c6e00bf3 d5a79147 06ca6351 14292967 " +
        "27b70a85 2e1b2138 4d2c6dfc 53380d13 650a7354 766a0abb 81c2c92e 92722c85 a2bfe8a1 a81a664b c24b8b70 c76c51a3 d192e819 d6990624 f40e3585 106aa070 " +
        "19a4c116 1e376c08 2748774c 34b0bcb5 391c0cb3 4ed8aa4a 5b9cca4f 682e6ff3 748f82ee 78a5636f 84c87814 8cc70208 90befffa a4506ceb bef9a3f7 c67178f2"
    ).split(" ").map { it.toUInt(16).toInt() }.toIntArray()
