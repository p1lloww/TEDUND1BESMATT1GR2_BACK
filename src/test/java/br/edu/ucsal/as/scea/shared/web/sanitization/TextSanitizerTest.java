package br.edu.ucsal.as.scea.shared.web.sanitization;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextSanitizerTest {

    @Test
    void stripsLeadingAndTrailingSpaces() {
        assertThat(TextSanitizer.sanitize("  UCSal  ")).isEqualTo("UCSal");
    }

    @Test
    void removesHtmlTags() {
        assertThat(TextSanitizer.sanitize("<b>Ana</b>")).isEqualTo("Ana");
        assertThat(TextSanitizer.sanitize("<script>alert(1)</script>")).isEqualTo("alert(1)");
    }

    @Test
    void keepsCommonCharactersThatAreNotTags() {
        assertThat(TextSanitizer.sanitize("P&D 3 < 5")).isEqualTo("P&D 3 < 5");
    }

    @Test
    void removesControlCharactersButKeepsLineBreaks() {
        assertThat(TextSanitizer.sanitize("a\u0000b\nc")).isEqualTo("ab\nc");
    }

    @Test
    void blankTextBecomesNull() {
        assertThat(TextSanitizer.sanitize("   ")).isNull();
        assertThat(TextSanitizer.sanitize(null)).isNull();
    }
}
