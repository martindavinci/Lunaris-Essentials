package io.github.martindavinci.lunaris.readaloud.text

/** Words with a full stop that do not end a sentence, by language. An unknown language gets them all. */
object Abbreviations {
    private val shared = setOf("e.g.", "i.e.", "vs.", "dr.", "prof.", "mr.", "mrs.", "ms.")

    private val byLanguage = mapOf(
        "it" to setOf(
            "es.", "p.es.", "ad.es.", "dott.", "dott.ssa", "sig.", "sig.ra", "sig.na", "ing.", "avv.", "arch.",
            "geom.", "cfr.", "art.", "pag.", "pagg.", "vol.", "cap.", "fig.", "tel.", "n.", "nn.", "p.", "pp.",
        ),
        "en" to setOf("jr.", "sr.", "st.", "fig.", "vol.", "pp.", "approx.", "dept."),
        "de" to setOf("z.", "bzw.", "usw.", "ca.", "vgl.", "evtl.", "ggf.", "u.a.", "d.h.", "s.", "nr.", "str.", "bspw."),
        "fr" to setOf("p.", "ex.", "cf.", "env.", "av.", "bd.", "m.", "mme.", "chap."),
        "es" to setOf("p.", "ej.", "sr.", "sra.", "srta.", "dra.", "ud.", "uds.", "pág.", "núm.", "aprox."),
        "pt" to setOf("p.", "ex.", "sr.", "sra.", "dra.", "pág.", "av.", "aprox."),
        "nl" to setOf("bijv.", "bv.", "o.a.", "m.b.t.", "d.w.z.", "blz.", "nr.", "dhr.", "mevr.", "ca."),
        "pl" to setOf("np.", "tzw.", "m.in.", "ok.", "ul.", "nr.", "str.", "godz.", "r."),
    ).mapValues { (_, words) -> shared + words }

    private val all = byLanguage.values.flatten().toSet()

    fun forLanguage(tag: String?): Set<String> = byLanguage[LanguageTags.primary(tag)] ?: all
}
