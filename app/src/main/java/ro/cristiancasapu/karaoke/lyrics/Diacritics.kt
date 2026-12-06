package ro.cristiancasapu.karaoke.lyrics

/** Local fix for lyrics files written by other programs: cedilla s/t and a-tilde become the correct forms.
 *  Missing diacritics are restored by the server (ringtone-api), not here. */
object Diacritics {
    private val MAP = mapOf('\u015f' to 'ș', '\u0163' to 'ț', '\u015e' to 'Ș', '\u0162' to 'Ț', '\u00e3' to 'ă', '\u00c3' to 'Ă')

    fun fixLegacy(text: String): String =
        if (text.none { it in MAP }) text else buildString(text.length) { for (c in text) append(MAP[c] ?: c) }
}
