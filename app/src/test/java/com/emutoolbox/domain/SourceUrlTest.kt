package com.emutoolbox.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourceUrlTest {

    private fun assertParses(input: String, owner: String, repo: String, host: RepoHost = RepoHost.GITHUB) {
        val parsed = parseSourceUrl(input)
        assertEquals(input, RepoRef(host, owner, repo), parsed)
    }

    private fun assertEden(input: String, owner: String, repo: String) = assertParses(input, owner, repo, RepoHost.EDEN)

    private fun assertRejected(input: String) = assertNull(input, parseSourceUrl(input))

    @Test
    fun `valid URL with trailing slash is normalised`() {
        val parsed = parseSourceUrl("https://github.com/hrydgard/ppsspp/")
        assertEquals("https://github.com/hrydgard/ppsspp", parsed?.url)
    }

    @Test
    fun `plain, dot-git and dot-git-slash forms are accepted`() {
        assertParses("https://github.com/hrydgard/ppsspp", "hrydgard", "ppsspp")
        assertParses("https://github.com/hrydgard/ppsspp.git", "hrydgard", "ppsspp")
        assertParses("https://github.com/hrydgard/ppsspp.git/", "hrydgard", "ppsspp")
        assertParses("https://github.com/hrydgard/ppsspp.GIT", "hrydgard", "ppsspp")
    }

    @Test
    fun `surrounding whitespace is ignored`() {
        assertParses("  https://github.com/a/b \t", "a", "b")
    }

    @Test
    fun `host and scheme match ignoring case, path casing is preserved`() {
        val parsed = parseSourceUrl("HTTPS://GitHub.COM/HRYDGARD/PPSSPP")
        assertEquals(RepoRef(RepoHost.GITHUB, "HRYDGARD", "PPSSPP"), parsed)
        assertEquals("https://github.com/HRYDGARD/PPSSPP", parsed?.url)
        assertEquals("hrydgard/ppsspp", parsed?.repoKey)
    }

    @Test
    fun `allowed characters in owner and repo`() {
        assertParses("https://github.com/my-org_1/re.po-name_2", "my-org_1", "re.po-name_2")
        assertParses("https://github.com/a/.dotfiles", "a", ".dotfiles")
    }

    @Test
    fun `http is rejected`() = assertRejected("http://github.com/hrydgard/ppsspp")

    @Test
    fun `other schemes are rejected`() {
        assertRejected("ftp://github.com/a/b")
        assertRejected("github.com/a/b")
        assertRejected("git@github.com:a/b.git")
    }

    @Test
    fun `other hosts are rejected`() {
        assertRejected("https://gitlab.com/a/b")
        assertRejected("https://www.github.com/a/b")
        assertRejected("https://github.com.evil.example/a/b")
        assertRejected("https://api.github.com/a/b")
    }

    @Test
    fun `releases page suffixes are accepted and dropped`() {
        val parsed = parseSourceUrl("https://github.com/sassiestrhihno/boxshelf-beta/releases")
        assertEquals("https://github.com/sassiestrhihno/boxshelf-beta", parsed?.url)
        assertParses(
            "https://github.com/sassiestrhihno/boxshelf-beta/releases/tag/v1.82.0-beta.8",
            "sassiestrhihno",
            "boxshelf-beta",
        )
        assertParses("https://github.com/hrydgard/ppsspp/releases/", "hrydgard", "ppsspp")
        assertParses("https://github.com/hrydgard/ppsspp/releases/latest", "hrydgard", "ppsspp")
        assertParses("https://github.com/hrydgard/ppsspp/releases/latest/", "hrydgard", "ppsspp")
        assertParses("https://github.com/a/b/releases/tag/v1.0%2Bbuild", "a", "b")
        assertParses("https://github.com/a/b/releases/tag/nested/tag/", "a", "b")
    }

    @Test
    fun `tree suffix is accepted and dropped`() {
        assertParses("https://github.com/hrydgard/ppsspp/tree/master", "hrydgard", "ppsspp")
        assertParses("https://github.com/hrydgard/ppsspp/tree/feature/x/", "hrydgard", "ppsspp")
    }

    @Test
    fun `other or incomplete suffixes are rejected`() {
        assertRejected("https://github.com/a/b/issues")
        assertRejected("https://github.com/a/b/releases/tag")
        assertRejected("https://github.com/a/b/releases/tag/")
        assertRejected("https://github.com/a/b/releases/download/v1/x.apk")
        assertRejected("https://github.com/a/b/releases/latest/extra")
        assertRejected("https://github.com/a/b/tree")
        assertRejected("https://github.com/a/b/tree/")
        assertRejected("https://github.com/a/b//releases")
        assertRejected("https://github.com/a/b/releases//")
        assertRejected("https://github.com/a/b/tree//x")
        assertRejected("https://github.com/a/b.git/releases")
        assertRejected("https://github.com/a/b/RELEASES")
    }

    @Test
    fun `query and fragment are rejected after a suffix`() {
        assertRejected("https://github.com/a/b/releases?page=2")
        assertRejected("https://github.com/a/b/releases#latest")
    }

    @Test
    fun `missing path segments are rejected`() {
        assertRejected("https://github.com/a")
        assertRejected("https://github.com/a/")
        assertRejected("https://github.com/")
        assertRejected("https://github.com")
    }

    @Test
    fun `empty segments are rejected`() {
        assertRejected("https://github.com//b")
        assertRejected("https://github.com/a//b")
        assertRejected("https://github.com/a/b//")
        assertRejected("https://github.com/a/.git")
    }

    @Test
    fun `dot segments are rejected`() {
        assertRejected("https://github.com/./b")
        assertRejected("https://github.com/a/..")
        assertRejected("https://github.com/../b")
    }

    @Test
    fun `encoded characters are rejected`() {
        assertRejected("https://github.com/a%2Fb/c")
        assertRejected("https://github.com/a/b%2F..")
        assertRejected("https://github.com/a/%62")
    }

    @Test
    fun `disallowed characters are rejected`() {
        assertRejected("https://github.com/a b/c")
        assertRejected("https://github.com/a/b~c")
        assertRejected("https://github.com/a/b+c")
    }

    @Test
    fun `port, user-info, query and fragment are rejected`() {
        assertRejected("https://github.com:443/a/b")
        assertRejected("https://user@github.com/a/b")
        assertRejected("https://user:pass@github.com/a/b")
        assertRejected("https://github.com/a/b?tab=readme")
        assertRejected("https://github.com/a/b#readme")
    }

    @Test
    fun `blank and garbage input is rejected`() {
        assertRejected("")
        assertRejected("   ")
        assertRejected("not a url")
        assertRejected("https://")
    }

    // git.eden-emu.dev

    @Test
    fun `Eden base URL is accepted and normalised`() {
        val parsed = parseSourceUrl("https://git.eden-emu.dev/eden-emu/eden/")
        assertEquals(RepoRef(RepoHost.EDEN, "eden-emu", "eden"), parsed)
        assertEquals("https://git.eden-emu.dev/eden-emu/eden", parsed?.url)
        assertEden("https://git.eden-emu.dev/eden-emu/eden", "eden-emu", "eden")
        assertEden("https://git.eden-emu.dev/eden-emu/eden.git", "eden-emu", "eden")
        assertEden("https://git.eden-emu.dev/eden-emu/eden.git/", "eden-emu", "eden")
    }

    @Test
    fun `Eden page suffixes are accepted and dropped`() {
        assertEden("https://git.eden-emu.dev/eden-emu/eden/releases", "eden-emu", "eden")
        assertEden("https://git.eden-emu.dev/eden-emu/eden/releases/", "eden-emu", "eden")
        assertEden("https://git.eden-emu.dev/eden-emu/eden/releases/latest", "eden-emu", "eden")
        assertEden("https://git.eden-emu.dev/eden-emu/eden/releases/tag/v0.2.1", "eden-emu", "eden")
        assertEden("https://git.eden-emu.dev/eden-emu/eden/src/branch/master", "eden-emu", "eden")
        assertEden("https://git.eden-emu.dev/eden-emu/eden/src/branch/feature/x/", "eden-emu", "eden")
    }

    @Test
    fun `Eden nightly releases page is normalised`() {
        assertEquals(
            "https://git.eden-emu.dev/eden-ci/nightly",
            parseSourceUrl("https://git.eden-emu.dev/eden-ci/nightly/releases")?.url,
        )
    }

    @Test
    fun `Eden host matches ignoring case`() {
        val parsed = parseSourceUrl("https://GIT.EDEN-EMU.DEV/eden-emu/eden.git")
        assertEquals(RepoRef(RepoHost.EDEN, "eden-emu", "eden"), parsed)
        assertEquals("https://git.eden-emu.dev/eden-emu/eden", parsed?.url)
    }

    @Test
    fun `Eden URLs that break the rules are rejected`() {
        assertRejected("http://git.eden-emu.dev/eden-emu/eden")
        assertRejected("https://git.eden-emu.dev:8443/a/b")
        assertRejected("https://user@git.eden-emu.dev/a/b")
        assertRejected("https://git.eden-emu.dev/a/b?tab=releases")
        assertRejected("https://git.eden-emu.dev/a/b#readme")
        assertRejected("https://git.eden-emu.dev/a")
        assertRejected("https://git.eden-emu.dev/a/b.git/releases")
        assertRejected("https://git.eden-emu.dev/a/b/src")
        assertRejected("https://git.eden-emu.dev/a/b/src/branch")
        assertRejected("https://git.eden-emu.dev/a/b/src/commit/abc")
    }

    @Test
    fun `hosts outside the allow-list are rejected`() {
        assertRejected("https://codeberg.org/a/b")
        assertRejected("https://eden-emu.dev/a/b")
        assertRejected("https://stable.eden-emu.dev/a/b")
        assertRejected("https://git.eden-emu.dev.evil.example/a/b")
    }

    @Test
    fun `a page suffix of one host is rejected on the other`() {
        assertRejected("https://git.eden-emu.dev/a/b/tree/main")
        assertRejected("https://github.com/a/b/src/branch/main")
    }

    @Test
    fun `repoKey is unchanged for GitHub and host-prefixed for Eden`() {
        assertEquals("hrydgard/ppsspp", parseSourceUrl("https://github.com/HRYDGARD/PPSSPP")?.repoKey)
        assertEquals("git.eden-emu.dev/eden-emu/eden", parseSourceUrl("https://git.eden-emu.dev/Eden-Emu/Eden")?.repoKey)
        assertEquals("a/b", repoKeyOf(RepoHost.GITHUB, "A", "B"))
        assertEquals("git.eden-emu.dev/a/b", repoKeyOf(RepoHost.EDEN, "A", "B"))
    }

    @Test
    fun `README example URLs parse`() {
        assertEquals("https://github.com/hrydgard/ppsspp", parseSourceUrl("https://github.com/hrydgard/ppsspp")?.url)
        assertEquals("https://git.eden-emu.dev/eden-emu/eden", parseSourceUrl("https://git.eden-emu.dev/eden-emu/eden")?.url)
        assertEquals("https://git.eden-emu.dev/eden-ci/nightly", parseSourceUrl("https://git.eden-emu.dev/eden-ci/nightly")?.url)
    }
}
