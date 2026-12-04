package io.github.danielyatacoblas.volumetra

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppLanguageTest {
    @Test
    fun emptyTagsFollowTheSystem() {
        assertThat(AppLanguage.fromTags("")).isEqualTo(AppLanguage.SYSTEM)
    }

    @Test
    fun plainTagsMatchTheirLanguage() {
        assertThat(AppLanguage.fromTags("es")).isEqualTo(AppLanguage.SPANISH)
        assertThat(AppLanguage.fromTags("en")).isEqualTo(AppLanguage.ENGLISH)
    }

    @Test
    fun regionalVariantsMatchTheirLanguage() {
        assertThat(AppLanguage.fromTags("es-PE")).isEqualTo(AppLanguage.SPANISH)
        assertThat(AppLanguage.fromTags("en-GB,es")).isEqualTo(AppLanguage.ENGLISH)
    }

    @Test
    fun unsupportedLanguageFallsBackToSystem() {
        assertThat(AppLanguage.fromTags("fr-FR")).isEqualTo(AppLanguage.SYSTEM)
    }

    @Test
    fun tagsRoundTrip() {
        AppLanguage.entries.forEach { assertThat(AppLanguage.fromTags(it.tag)).isEqualTo(it) }
    }
}
