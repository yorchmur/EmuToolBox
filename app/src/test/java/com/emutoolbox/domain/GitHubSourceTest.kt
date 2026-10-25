package com.emutoolbox.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubSourceTest {

    private fun assertParses(input: String, owner: String, repo: String) {
        val parsed = parseGitHubSource(input)
        assertEquals(input, GitHubRepo(owner, repo), parsed)
    }

    private fun assertRejected(input: String) = assertNull(input, parseGitHubSource(input))

    @Test
    fun `valid URL with trailing slash is normalised`() {
        val parsed = parseGitHubSource("https://github.com/hrydgard/ppsspp/")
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
        val parsed = parseGitHubSource("HTTPS://GitHub.COM/HRYDGARD/PPSSPP")
        assertEquals(GitHubRepo("HRYDGARD", "PPSSPP"), parsed)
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
    fun `extra or missing path segments are rejected`() {
        assertRejected("https://github.com/a/b/releases")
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
}
