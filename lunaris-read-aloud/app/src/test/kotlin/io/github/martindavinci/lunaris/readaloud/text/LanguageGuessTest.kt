package io.github.martindavinci.lunaris.readaloud.text

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LanguageGuessTest {

    @Test fun latinLanguages_byTheirCommonWords() {
        assertThat(LanguageGuess.of("Il traghetto attraccò poco dopo mezzogiorno. Marta scese per ultima, con la valigia che le batteva contro il ginocchio.")).isEqualTo("it")
        assertThat(LanguageGuess.of("The ferry docked shortly after noon. Marta got off last, with the suitcase knocking against her knee at every step.")).isEqualTo("en")
        assertThat(LanguageGuess.of("Die Fähre legte kurz nach Mittag an. Marta stieg als Letzte aus, und der Koffer schlug ihr bei jedem Schritt gegen das Knie.")).isEqualTo("de")
        assertThat(LanguageGuess.of("El ferry atracó poco después del mediodía. Marta bajó la última, con la maleta que le golpeaba la rodilla a cada paso.")).isEqualTo("es")
        assertThat(LanguageGuess.of("Le ferry accosta peu après midi. Marta descendit la dernière, avec la valise qui lui battait le genou à chaque pas.")).isEqualTo("fr")
        assertThat(LanguageGuess.of("De veerboot legde kort na het middaguur aan. Marta stapte als laatste uit, en de koffer sloeg bij elke stap tegen haar knie.")).isEqualTo("nl")
        assertThat(LanguageGuess.of("Prom przybił do brzegu tuż po południu. Marta wysiadła ostatnia, a walizka obijała się jej o kolano przy każdym kroku, ale to nie jest problem.")).isEqualTo("pl")
        assertThat(LanguageGuess.of("O ferry atracou pouco depois do meio-dia. A Marta saiu em último lugar, com a mala que lhe batia no joelho a cada passo, não é?")).isEqualTo("pt")
    }

    @Test fun asianLanguages_byTheirScript() {
        assertThat(LanguageGuess.of("フェリーは正午過ぎに着岸した。マルタは最後に降りた。")).isEqualTo("ja")
        assertThat(LanguageGuess.of("여객선은 정오가 조금 지나 부두에 닿았다. 마르타는 마지막으로 내렸다.")).isEqualTo("ko")
        assertThat(LanguageGuess.of("渡轮在中午刚过时靠岸。玛尔塔最后一个下船。")).isEqualTo("zh")
    }

    @Test fun tooLittleOrUnclear_isNull() {
        assertThat(LanguageGuess.of("Ok.")).isNull()
        assertThat(LanguageGuess.of("12 34 56 --- ***")).isNull()
        assertThat(LanguageGuess.of("")).isNull()
    }
}
