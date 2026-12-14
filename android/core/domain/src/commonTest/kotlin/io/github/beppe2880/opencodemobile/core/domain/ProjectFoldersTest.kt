package io.github.beppe2880.opencodemobile.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProjectFoldersTest {

    @Test
    fun linuxTempFoldersMatchByWholeFolders() {
        val tmp = "/tmp/opencode"
        assertTrue(ProjectFolders.isTemporary("/tmp/opencode/fs-scratch", tmp))
        assertTrue(ProjectFolders.isTemporary("/tmp/x/", null))
        assertTrue(ProjectFolders.isTemporary("/tmp", null))
        assertTrue(ProjectFolders.isTemporary("/var/tmp/build", null))
        assertFalse(ProjectFolders.isTemporary("/tmpfiles/app", tmp))
        assertFalse(ProjectFolders.isTemporary("/home/dev/tmp/app", tmp))
        assertFalse(ProjectFolders.isTemporary("/home/dev/projects/app", tmp))
        // Linux is case sensitive: /TMP is another folder.
        assertFalse(ProjectFolders.isTemporary("/TMP/app", null))
    }

    @Test
    fun macOsRealPathsMatchTheUnresolvedServerTemp() {
        val tmp = "/var/folders/xy/abc123/T/opencode"
        assertTrue(ProjectFolders.isTemporary("/private/var/folders/xy/abc123/T/opencode/scratch", tmp))
        assertTrue(ProjectFolders.isTemporary("/private/var/folders/xy/abc123/T/other", null))
        assertTrue(ProjectFolders.isTemporary("/private/tmp/x", null))
        assertTrue(ProjectFolders.isTemporary("/Private/TMP/x", null))
        assertTrue(ProjectFolders.isTemporary("/private/var/tmp/x", null))
        assertTrue(ProjectFolders.isTemporary("/var/folders/xy/abc123/t/x", null))
        assertFalse(ProjectFolders.isTemporary("/private/var/folders/xy/abc123/C/x", null))
        assertFalse(ProjectFolders.isTemporary("/private/etc/x", tmp))
        assertFalse(ProjectFolders.isTemporary("/Users/dev/Projects/app", tmp))
    }

    @Test
    fun windowsTempFoldersIgnoreCase() {
        val tmp = "C:\\Users\\Dev\\AppData\\Local\\Temp\\opencode"
        assertTrue(ProjectFolders.isTemporary("C:\\Users\\Dev\\AppData\\Local\\Temp\\opencode\\scratch", tmp))
        assertTrue(ProjectFolders.isTemporary("c:\\users\\dev\\appdata\\local\\temp\\x", tmp))
        assertTrue(ProjectFolders.isTemporary("D:\\Profiles\\other\\APPDATA\\Local\\TEMP\\x\\", null))
        assertTrue(ProjectFolders.isTemporary("C:/Windows/Temp/x", null))
        assertFalse(ProjectFolders.isTemporary("C:\\Users\\Dev\\AppData\\Local\\Temp2\\x", tmp))
        assertFalse(ProjectFolders.isTemporary("C:\\Temp2\\x", tmp))
        assertFalse(ProjectFolders.isTemporary("C:\\Users\\Dev\\source\\tmp", tmp))
        assertFalse(ProjectFolders.isTemporary("C:\\Users\\Dev\\source\\repos\\app", tmp))
    }

    @Test
    fun uncPathsMatchTheServerTempOnTheSameShare() {
        val tmp = "\\\\host\\share\\Temp\\opencode"
        assertTrue(ProjectFolders.isTemporary("\\\\HOST\\Share\\temp\\x", tmp))
        assertFalse(ProjectFolders.isTemporary("\\\\host\\other\\Temp\\x", tmp))
        assertFalse(ProjectFolders.isTemporary("\\\\host\\share\\Temp2\\x", tmp))
        assertTrue(ProjectFolders.isTemporary("\\\\host\\share\\Users\\dev\\AppData\\Local\\Temp\\x", null))
    }

    @Test
    fun customServerTempCountsOnlyWhenNamedLikeOne() {
        assertTrue(ProjectFolders.isTemporary("/home/dev/.cache/tmp/x", "/home/dev/.cache/tmp/opencode"))
        assertTrue(ProjectFolders.isTemporary("/scratch/TEMP/x", "/scratch/TEMP/opencode"))
        // TMPDIR set to the home folder must not hide every project.
        assertFalse(ProjectFolders.isTemporary("/home/dev/app", "/home/dev/opencode"))
        assertFalse(ProjectFolders.isTemporary("/home/dev/app", "/opencode"))
        assertFalse(ProjectFolders.isTemporary("/home/dev/app", ""))
        // A server path of another platform never matches.
        assertFalse(ProjectFolders.isTemporary("/scratch/tmp/x", "C:\\scratch\\tmp\\opencode"))
    }

    @Test
    fun relativeOrEmptyDirectoriesAreUsualFolders() {
        assertFalse(ProjectFolders.isTemporary("tmp/x", "/tmp/opencode"))
        assertFalse(ProjectFolders.isTemporary("", "/tmp/opencode"))
        assertFalse(ProjectFolders.isWorktree("opencode/worktree/abc123/feature"))
        assertNull(ProjectFolders.kind("", null))
    }

    @Test
    fun worktreesAreInOpenCodesDefaultFolderOnEveryPlatform() {
        assertTrue(ProjectFolders.isWorktree("/home/dev/.local/share/opencode/worktree/abc123/feature"))
        assertTrue(ProjectFolders.isWorktree("/Users/dev/.local/share/opencode/worktree/abc123/feature/"))
        assertTrue(ProjectFolders.isWorktree("/data/xdg/opencode/worktree/abc123/feature/src"))
        assertTrue(ProjectFolders.isWorktree("C:\\Users\\Dev\\.local\\share\\OpenCode\\Worktree\\abc123\\feature"))
        assertTrue(ProjectFolders.isWorktree("\\\\host\\share\\dev\\.local\\share\\opencode\\worktree\\abc123\\feature"))
        // The worktree folder itself and a project's folder are no worktree.
        assertFalse(ProjectFolders.isWorktree("/home/dev/.local/share/opencode/worktree/abc123"))
        assertFalse(ProjectFolders.isWorktree("/home/dev/projects/opencode"))
        assertFalse(ProjectFolders.isWorktree("/home/dev/projects/opencode-worktree/abc123/feature"))
        // POSIX paths keep their case.
        assertFalse(ProjectFolders.isWorktree("/home/dev/.local/share/OpenCode/Worktree/abc123/feature"))
    }

    @Test
    fun kindPrefersTemporaryAndOptionsListOnlyWhatIsShown() {
        assertEquals(ProjectFolderKind.Temporary, ProjectFolders.kind("/tmp/opencode/worktree/abc123/x", "/tmp/opencode"))
        assertEquals(ProjectFolderKind.Worktree, ProjectFolders.kind("/home/dev/.local/share/opencode/worktree/abc123/x"))
        assertNull(ProjectFolders.kind("/home/dev/app", "/tmp/opencode"))

        val defaults = ProjectListOptions()
        assertEquals(ProjectSort.MostUsed, defaults.sort)
        assertTrue(defaults.shows(null))
        assertFalse(defaults.shows(ProjectFolderKind.Temporary))
        assertFalse(defaults.shows(ProjectFolderKind.Worktree))
        assertTrue(defaults.copy(showTemporary = true).shows(ProjectFolderKind.Temporary))
        assertTrue(defaults.copy(showWorktrees = true).shows(ProjectFolderKind.Worktree))
    }
}
