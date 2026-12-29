package app.mugi.reader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageResolverTest {
    @Test fun `FR-08 maps common tags to profiles`() {
        listOf("ja", "jpn", "JA", "ja-JP").forEach { assertEquals(it, Profile.Japanese, LanguageResolver.profileFor(it)) }
        listOf("zh", "chi", "zho", "zh-CN", "zh_Hans", "cmn", "chs").forEach { assertEquals(it, Profile.Chinese, LanguageResolver.profileFor(it)) }
        assertNull(LanguageResolver.profileFor("en"))
        assertNull(LanguageResolver.profileFor(null))
    }

    @Test fun `FR-08 D-11 override, then track language, then last used`() {
        assertEquals(Profile.Chinese, LanguageResolver.resolve(Profile.Chinese, "ja", Profile.Japanese))
        assertEquals(Profile.Japanese, LanguageResolver.resolve(null, "jpn", Profile.Chinese))
        assertEquals(Profile.Chinese, LanguageResolver.resolve(null, null, Profile.Chinese))
        assertEquals(Profile.Japanese, LanguageResolver.resolve(null, "und", Profile.Japanese))
    }

    @Test fun `FR-08 choosing the track's own profile clears the override`() {
        assertEquals(null, LanguageResolver.overrideFor(Profile.Japanese, "jpn"))
        assertEquals(Profile.Chinese, LanguageResolver.overrideFor(Profile.Chinese, "jpn"))
    }

    @Test fun `FR-08 a choice on an untagged track is kept`() {
        assertEquals(Profile.Japanese, LanguageResolver.overrideFor(Profile.Japanese, null))
    }
}
