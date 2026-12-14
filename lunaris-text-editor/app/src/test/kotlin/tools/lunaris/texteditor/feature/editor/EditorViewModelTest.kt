package tools.lunaris.texteditor.feature.editor

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import tools.lunaris.texteditor.data.Associations
import tools.lunaris.texteditor.data.FakeAssociationStore
import tools.lunaris.texteditor.data.FakeColorSchemeStore
import tools.lunaris.texteditor.data.FakeRecentsStore
import tools.lunaris.texteditor.data.FakeSessionStore
import tools.lunaris.texteditor.data.FakeToolbarStore
import tools.lunaris.texteditor.feature.editor.toolbar.ToolbarConfig
import tools.lunaris.texteditor.feature.editor.toolbar.ToolbarItem
import tools.lunaris.texteditor.data.PersistedSession
import tools.lunaris.texteditor.data.PersistedTab
import tools.lunaris.texteditor.data.SessionManager
import tools.lunaris.texteditor.document.EncodingCodec
import tools.lunaris.texteditor.file.FakeFileGateway
import tools.lunaris.texteditor.file.FileRef
import tools.lunaris.texteditor.file.FileRepository
import tools.lunaris.texteditor.syntax.CharsetCatalog
import tools.lunaris.texteditor.syntax.ColorSchemeCatalog
import tools.lunaris.texteditor.syntax.LanguageCatalog
import tools.lunaris.texteditor.syntax.LanguageDefinition
import tools.lunaris.texteditor.syntax.SyntaxResolver
import tools.lunaris.texteditor.syntax.SyntaxSelection
import tools.lunaris.texteditor.settings.EditorSettings
import tools.lunaris.texteditor.settings.FakeSettingsStore
import tools.lunaris.texteditor.util.MainDispatcherRule
import java.nio.charset.StandardCharsets

class EditorViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val gateway = FakeFileGateway()
    // Main is the rule's test dispatcher, so decode/encode stay on the test scheduler.
    private val repo = FileRepository(gateway, EncodingCodec(), kotlinx.coroutines.Dispatchers.Main)
    private val catalog = LanguageCatalog(
        listOf(
            LanguageDefinition("plaintext", "Plain text", null, null, listOf("txt")),
            LanguageDefinition("python", "Python", "source.python", "grammars/python.json", listOf("py")),
        )
    )
    private val resolver = SyntaxResolver(catalog)
    private val recents = FakeRecentsStore()
    private val session = FakeSessionStore()
    private val toolbar = FakeToolbarStore()
    private val assoc = FakeAssociationStore()
    private val settings = FakeSettingsStore()
    private val fileMemory = tools.lunaris.texteditor.data.FakeFileMemoryStore()

    private val documentIo = DocumentIo(repo, recents, resolver)

    private fun newVm() = EditorViewModel(
        documentIo = documentIo,
        syntaxResolver = resolver,
        defaultColorSchemeId = "sunburst",
        languageCatalog = catalog,
        colorSchemeCatalog = ColorSchemeCatalog(emptyList(), ""),
        charsetCatalog = CharsetCatalog(),
        colorSchemeStore = FakeColorSchemeStore(),
        recentsStore = recents,
        sessionManager = SessionManager(session, resolver, repo),
        toolbarStore = toolbar,
        associationStore = assoc,
        settingsStore = settings,
        previewHolder = tools.lunaris.texteditor.preview.PreviewHolder(),
        fileMemory = fileMemory,
    )

    @Test
    fun save_whenTargetNotWritable_requestsSaveAsInsteadOfError() = runTest {
        val vm = newVm()
        val ref = FileRef("content://shared/read-only.txt")
        gateway.store[ref.uri] = "hello".toByteArray()
        vm.openFile(ref)
        advanceUntilIdle()
        // Source grants read but not write → saving should request Save As, not raise a save error.
        gateway.denied.add(ref.uri)
        vm.save(ref)
        advanceUntilIdle()
        assertThat(vm.state.value.saveAsTabId).isEqualTo(vm.state.value.activeTabId)
        assertThat(vm.state.value.errorKind).isNull()
    }

    @Test
    fun startsWithOneUntitledTab() {
        val vm = newVm()
        assertThat(vm.state.value.tabs).hasSize(1)
        assertThat(vm.state.value.title).isEqualTo("untitled")
    }

    @Test
    fun newTab_addsAndActivates() {
        val vm = newVm()
        vm.newTab()
        assertThat(vm.state.value.tabs).hasSize(2)
    }

    @Test
    fun openFile_addsTab_autoDetectsSyntax_andRecords() = runTest {
        val vm = newVm()
        val ref = FileRef("content://doc/p")
        gateway.store[ref.uri] = "print(1)".toByteArray(StandardCharsets.UTF_8)
        gateway.names[ref.uri] = "main.py"
        vm.openFile(ref)
        advanceUntilIdle()
        // Opening a file from the launch scratch tab replaces it — no stray empty tab beside it.
        assertThat(vm.state.value.tabs).hasSize(1)
        assertThat(vm.state.value.title).isEqualTo("main.py")
        assertThat(vm.state.value.scopeName).isEqualTo("source.python")
        assertThat(recents.flow.value.map { it.uri }).contains(ref.uri)
    }

    @Test
    fun reopenSameFile_afterClose_showsItAgain() = runTest {
        val vm = newVm()
        val ref = FileRef("content://doc/p")
        gateway.store[ref.uri] = "print(1)".toByteArray(StandardCharsets.UTF_8)
        gateway.names[ref.uri] = "main.py"
        vm.openFile(ref)
        advanceUntilIdle()
        assertThat(vm.state.value.title).isEqualTo("main.py")
        // Close it (single tab → fresh untitled scratch).
        vm.closeTab(vm.state.value.activeTabId)
        assertThat(vm.state.value.title).isEqualTo("untitled")
        // Reopen the SAME file.
        vm.openFile(ref)
        advanceUntilIdle()
        assertThat(vm.state.value.title).isEqualTo("main.py")
        assertThat(vm.state.value.text).isEqualTo("print(1)")
        assertThat(vm.state.value.tabs).hasSize(1)
    }

    @Test
    fun contentChanged_marksActiveDirty_only() {
        val vm = newVm()
        vm.newTab()
        vm.onContentChanged("edit")
        assertThat(vm.state.value.dirty).isTrue()
        vm.switchTab(vm.state.value.tabs.first().id)
        assertThat(vm.state.value.dirty).isFalse()
    }

    @Test
    fun switchTab_restoresThatTabsText() {
        val vm = newVm()
        vm.onContentChanged("first")
        val firstId = vm.state.value.activeTabId
        vm.newTab()
        vm.onContentChanged("second")
        vm.switchTab(firstId)
        assertThat(vm.state.value.text).isEqualTo("first")
    }

    @Test
    fun save_writesActive_clearsDirty_records() = runTest {
        val vm = newVm()
        vm.onContentChanged("data")
        val ref = FileRef("content://doc/s")
        vm.save(ref)
        advanceUntilIdle()
        assertThat(String(gateway.store[ref.uri]!!, StandardCharsets.UTF_8)).isEqualTo("data")
        assertThat(vm.state.value.dirty).isFalse()
        assertThat(recents.flow.value.map { it.uri }).contains(ref.uri)
    }

    @Test
    fun closeTab_removesIt() {
        val vm = newVm()
        vm.newTab()
        val id = vm.state.value.activeTabId
        vm.closeTab(id)
        assertThat(vm.state.value.tabs).hasSize(1)
    }

    @Test
    fun closingLastTab_leavesFreshUntitled() {
        val vm = newVm()
        vm.onContentChanged("x")
        vm.closeTab(vm.state.value.activeTabId)
        assertThat(vm.state.value.tabs).hasSize(1)
        assertThat(vm.state.value.dirty).isFalse()
        assertThat(vm.state.value.text).isEqualTo("")
    }

    @Test
    fun setSyntaxExplicit_updatesActiveScope() {
        val vm = newVm()
        vm.setSyntax(SyntaxSelection.Explicit("python"))
        assertThat(vm.state.value.scopeName).isEqualTo("source.python")
    }

    @Test
    fun setColorScheme_updatesState() {
        val vm = newVm()
        vm.setColorScheme("base16-tomorrow-night")
        assertThat(vm.state.value.colorSchemeId).isEqualTo("base16-tomorrow-night")
    }

    @Test
    fun reopenWithEncoding_redecodesActive() = runTest {
        val vm = newVm()
        val ref = FileRef("content://doc/e")
        gateway.store[ref.uri] = byteArrayOf(0x61, 0x62)
        gateway.names[ref.uri] = "a.txt"
        vm.openFile(ref)
        advanceUntilIdle()
        vm.reopenWithEncoding(StandardCharsets.ISO_8859_1)
        advanceUntilIdle()
        assertThat(vm.state.value.charset).isEqualTo(StandardCharsets.ISO_8859_1)
        assertThat(vm.state.value.text).isEqualTo("ab")
    }

    @Test
    fun editDuringSave_keepsDirty() = runTest {
        val vm = newVm()
        vm.onContentChanged("A")
        val ref = FileRef("content://doc/x")
        vm.save(ref)              // captures "A"; coroutine body is queued, not yet run
        vm.onContentChanged("AB") // user edits in-memory before save completes
        advanceUntilIdle()        // save body runs: writes "A", baseline becomes "A"
        assertThat(String(gateway.store[ref.uri]!!, StandardCharsets.UTF_8)).isEqualTo("A")
        assertThat(vm.state.value.text).isEqualTo("AB")
        assertThat(vm.state.value.dirty).isTrue()
    }

    @Test
    fun openFile_failure_setsErrorAndClearsLoading() = runTest {
        val vm = newVm()
        vm.openFile(FileRef("content://missing")) // no bytes in fake gateway -> readBytes throws
        advanceUntilIdle()
        assertThat(vm.state.value.error).isNotNull()
        assertThat(vm.state.value.isLoading).isFalse()
    }

    @Test
    fun openFile_failure_setsOpenErrorKind() = runTest {
        val vm = newVm()
        vm.openFile(FileRef("content://missing")) // no bytes in fake gateway -> readBytes throws
        advanceUntilIdle()
        assertThat(vm.state.value.errorKind).isEqualTo(EditorErrorKind.OPEN)
    }

    @Test
    fun openFile_securityException_setsReauthorizeUri_notError() = runTest {
        val vm = newVm()
        val ref = FileRef("content://expired")
        gateway.denied.add(ref.uri)
        vm.openFile(ref)
        advanceUntilIdle()
        assertThat(vm.state.value.reauthorizeUri).isEqualTo(ref.uri)
        assertThat(vm.state.value.errorKind).isNull()
        assertThat(vm.state.value.isLoading).isFalse()
        vm.consumeReauthorize()
        assertThat(vm.state.value.reauthorizeUri).isNull()
    }

    @Test
    fun openFile_fileNotFound_removesFromRecents_andFlagsNotFound() = runTest {
        val vm = newVm()
        val ref = FileRef("content://gone")
        recents.flow.value = listOf(tools.lunaris.texteditor.data.RecentEntry(ref.uri, "gone.txt"))
        gateway.gone.add(ref.uri)
        vm.openFile(ref)
        advanceUntilIdle()
        assertThat(vm.state.value.errorKind).isEqualTo(EditorErrorKind.NOT_FOUND)
        assertThat(recents.flow.value.map { it.uri }).doesNotContain(ref.uri)
        assertThat(vm.state.value.reauthorizeUri).isNull()
    }

    @Test
    fun restoresPersistedTabsOnInit() = runTest {
        gateway.store["content://1"] = "code".toByteArray()
        val seeded = FakeSessionStore(
            PersistedSession(
                activeId = "t2",
                tabs = listOf(
                    PersistedTab("t1", "content://1", "a.kt", "code", false, "UTF-8", "LF", null),
                    PersistedTab("t2", null, "draft.txt", "hello", true, "UTF-8", "LF", null),
                ),
            )
        )
        settings.flow.value = EditorSettings(sessionRestore = true)
        val vm = EditorViewModel(
            DocumentIo(repo, recents, resolver), resolver, "sunburst", catalog,
            ColorSchemeCatalog(emptyList(), ""), CharsetCatalog(),
            FakeColorSchemeStore(), recents, SessionManager(seeded, resolver, repo), toolbar,
            assoc, settings, tools.lunaris.texteditor.preview.PreviewHolder(), fileMemory,
        )
        advanceUntilIdle()
        assertThat(vm.state.value.tabs.map { it.title }).containsExactly("a.kt", "draft.txt")
        assertThat(vm.state.value.activeTabId).isEqualTo("t2")
        assertThat(vm.state.value.dirty).isTrue()
    }

    @Test
    fun doesNotRestore_whenSessionRestoreDisabled() = runTest {
        val seeded = FakeSessionStore(
            PersistedSession("t1", listOf(PersistedTab("t1", "content://1", "a.kt", "x", false, "UTF-8", "LF", null)))
        )
        settings.flow.value = EditorSettings(sessionRestore = false)
        val vm = EditorViewModel(
            DocumentIo(repo, recents, resolver), resolver, "sunburst", catalog,
            ColorSchemeCatalog(emptyList(), ""), CharsetCatalog(),
            FakeColorSchemeStore(), recents, SessionManager(seeded, resolver, repo), toolbar,
            assoc, settings, tools.lunaris.texteditor.preview.PreviewHolder(), fileMemory,
        )
        advanceUntilIdle()
        // restore is gated off -> the single fresh untitled tab remains
        assertThat(vm.state.value.tabs).hasSize(1)
        assertThat(vm.state.value.title).isEqualTo("untitled")
    }

    @Test
    fun snapshotSession_writesAllOpenTabs() = runTest {
        val vm = newVm()
        vm.onContentChanged("draft")
        vm.newTab()
        vm.snapshotSession()
        advanceUntilIdle()
        assertThat(session.saved).isNotNull()
        assertThat(session.saved!!.tabs).hasSize(2)
    }

    @Test
    fun autosave_savesDirtyFileBackedTabs_only() = runTest {
        val vm = newVm()
        val ref = FileRef("content://doc/a")
        gateway.store[ref.uri] = "orig".toByteArray(StandardCharsets.UTF_8)
        gateway.names[ref.uri] = "a.txt"
        vm.openFile(ref)
        advanceUntilIdle()
        vm.onContentChanged("edited")  // active file tab now dirty
        vm.newTab()
        vm.onContentChanged("draft")   // untitled dirty tab (must NOT be saved)

        vm.autosave()
        advanceUntilIdle()

        assertThat(String(gateway.store[ref.uri]!!, StandardCharsets.UTF_8)).isEqualTo("edited")
        val fileTabId = vm.state.value.tabs.first { it.title == "a.txt" }.id
        vm.switchTab(fileTabId)
        assertThat(vm.state.value.dirty).isFalse()
    }

    @Test
    fun toggleWordWrap_flips() {
        val vm = newVm()
        val before = vm.state.value.wordWrap
        vm.toggleWordWrap()
        assertThat(vm.state.value.wordWrap).isEqualTo(!before)
    }

    @Test
    fun applyViewDefaults_appliesOnlyOnce() {
        val vm = newVm()
        vm.applyViewDefaults(wordWrap = false, accessoryBar = true)
        assertThat(vm.state.value.wordWrap).isFalse()
        assertThat(vm.state.value.accessoryVisible).isTrue()
        vm.toggleWordWrap()
        // Coming back from Settings applies the defaults again: session toggles must survive.
        vm.applyViewDefaults(wordWrap = false, accessoryBar = false)
        assertThat(vm.state.value.wordWrap).isTrue()
        assertThat(vm.state.value.accessoryVisible).isTrue()
    }

    @Test
    fun saveAs_givenTab_savesThatTab_andResolvesItsLanguage() = runTest {
        val vm = newVm()
        vm.onContentChanged("print(1)")
        val first = vm.state.value.activeTabId
        vm.newTab()
        gateway.names["content://x/script.py"] = "script.py"
        vm.save(FileRef("content://x/script.py"), tabId = first)
        advanceUntilIdle()
        assertThat(String(gateway.store.getValue("content://x/script.py"))).isEqualTo("print(1)")
        vm.switchTab(first)
        assertThat(vm.state.value.scopeName).isEqualTo("source.python")
    }

    @Test
    fun toggleReadOnly_setsActiveReadOnly() {
        val vm = newVm()
        assertThat(vm.state.value.readOnly).isFalse()
        vm.toggleReadOnly()
        assertThat(vm.state.value.readOnly).isTrue()
    }

    @Test
    fun setToolbar_persistsAndUpdatesState() = runTest {
        val vm = newVm()
        val c = ToolbarConfig.DEFAULT.toggled(ToolbarItem.UNDO, false)
        vm.setToolbar(c)
        advanceUntilIdle()
        assertThat(vm.state.value.toolbar).isEqualTo(c)
        assertThat(toolbar.flow.value).isEqualTo(c)
    }

    @Test
    fun toolbar_loadedOnInit() = runTest {
        val c = ToolbarConfig.DEFAULT.toggled(ToolbarItem.PASTE, false)
        toolbar.flow.value = c
        val vm = newVm()
        advanceUntilIdle()
        assertThat(vm.state.value.toolbar).isEqualTo(c)
    }

    @Test
    fun openFile_usesAssociationForSyntax() = runTest {
        assoc.flow.value = Associations.empty().put("txt", "python")
        val vm = newVm()
        advanceUntilIdle()
        val ref = FileRef("content://doc/n")
        gateway.store[ref.uri] = "x".toByteArray(StandardCharsets.UTF_8)
        gateway.names[ref.uri] = "notes.txt"
        vm.openFile(ref)
        advanceUntilIdle()
        assertThat(vm.state.value.scopeName).isEqualTo("source.python")
    }

    @Test
    fun newTab_usesDefaultLineEndingFromSettings() = runTest {
        settings.flow.value = EditorSettings(defaultLineEnding = "CRLF")
        val vm = newVm()
        advanceUntilIdle()
        vm.newTab()
        assertThat(vm.state.value.lineEnding).isEqualTo(tools.lunaris.texteditor.document.LineEnding.CRLF)
    }

    @Test
    fun newTab_usesCrLineEnding_whenSettingIsCr() = runTest {
        settings.flow.value = EditorSettings(defaultLineEnding = "CR")
        val vm = newVm()
        advanceUntilIdle()
        vm.newTab()
        assertThat(vm.state.value.lineEnding).isEqualTo(tools.lunaris.texteditor.document.LineEnding.CR)
    }

    @Test
    fun openFile_usesDefaultEncoding_whenNotAuto() = runTest {
        settings.flow.value = EditorSettings(defaultEncoding = "ISO-8859-1")
        val vm = newVm()
        advanceUntilIdle()
        val ref = FileRef("content://doc/enc2")
        gateway.store[ref.uri] = byteArrayOf(0x61, 0x62)
        gateway.names[ref.uri] = "a.txt"
        vm.openFile(ref); advanceUntilIdle()
        assertThat(vm.state.value.charset).isEqualTo(java.nio.charset.Charset.forName("ISO-8859-1"))
    }

    @Test
    fun openFile_withGoto_setsPendingGoToLine() = runTest {
        val vm = newVm(); advanceUntilIdle()
        val ref = FileRef("content://bm/1")
        gateway.store[ref.uri] = "a\nb\nc".toByteArray(Charsets.UTF_8); gateway.names[ref.uri] = "f.txt"
        vm.openFile(ref, gotoLine = 2); advanceUntilIdle()
        assertThat(vm.state.value.pendingGoToLine).isEqualTo(2)
    }

    @Test
    fun consumeGoToLine_clearsIt() = runTest {
        val vm = newVm(); advanceUntilIdle()
        val ref = FileRef("content://bm/2")
        gateway.store[ref.uri] = "x".toByteArray(Charsets.UTF_8); gateway.names[ref.uri] = "g.txt"
        vm.openFile(ref, gotoLine = 1); advanceUntilIdle()
        vm.consumeGoToLine()
        assertThat(vm.state.value.pendingGoToLine).isNull()
    }

    @Test
    fun openFile_sameUriTwice_reusesTab_noDuplicate() = runTest {
        val vm = newVm(); advanceUntilIdle()
        val ref = FileRef("content://bm/3")
        gateway.store[ref.uri] = "hello".toByteArray(Charsets.UTF_8); gateway.names[ref.uri] = "h.txt"
        vm.openFile(ref); advanceUntilIdle()
        val countAfterFirst = vm.state.value.tabs.size
        vm.openFile(ref, gotoLine = 3); advanceUntilIdle()
        assertThat(vm.state.value.tabs.size).isEqualTo(countAfterFirst) // no duplicate
        assertThat(vm.state.value.pendingGoToLine).isEqualTo(3)
    }

    @Test
    fun openFile_withoutGoto_leavesPendingNull() = runTest {
        val vm = newVm(); advanceUntilIdle()
        val ref = FileRef("content://bm/4")
        gateway.store[ref.uri] = "y".toByteArray(Charsets.UTF_8); gateway.names[ref.uri] = "i.txt"
        vm.openFile(ref); advanceUntilIdle()
        assertThat(vm.state.value.pendingGoToLine).isNull()
    }

    @Test
    fun openFile_autoDetects_whenEncodingIsAuto() = runTest {
        settings.flow.value = EditorSettings(defaultEncoding = "Auto")
        val vm = newVm()
        advanceUntilIdle()
        val ref = FileRef("content://doc/utf8auto")
        gateway.store[ref.uri] = "ciao".toByteArray(Charsets.UTF_8)
        gateway.names[ref.uri] = "b.txt"
        vm.openFile(ref); advanceUntilIdle()
        assertThat(vm.state.value.charset).isEqualTo(Charsets.UTF_8)
    }

    @Test
    fun save_switchesTabToUtf8_andNotifies_whenTextDoesNotFitCharset() = runTest {
        val vm = newVm(); advanceUntilIdle()
        val ref = FileRef("content://doc/latin1")
        gateway.store[ref.uri] = byteArrayOf(0x63, 0x61, 0x66, 0xE9.toByte()) // "café" in Latin-1
        gateway.names[ref.uri] = "l.txt"
        vm.openFile(ref); advanceUntilIdle()
        assertThat(vm.state.value.charset).isEqualTo(StandardCharsets.ISO_8859_1)
        vm.onContentChanged("café €")
        vm.save(ref); advanceUntilIdle()
        assertThat(String(gateway.store[ref.uri]!!, StandardCharsets.UTF_8)).isEqualTo("café €")
        assertThat(vm.state.value.charset).isEqualTo(StandardCharsets.UTF_8)
        assertThat(vm.state.value.dirty).isFalse()
        assertThat(vm.state.value.errorKind).isEqualTo(EditorErrorKind.SAVED_AS_UTF8)
    }

    @Test
    fun slowSessionRestore_doesNotClobberSharedTextOpenedMeanwhile() = runTest {
        session.flow.value = PersistedSession("t1", listOf(PersistedTab("t1", null, "draft.txt", "old", true, "UTF-8", "LF", null)))
        session.gate = kotlinx.coroutines.CompletableDeferred()
        settings.flow.value = EditorSettings(sessionRestore = true)
        val vm = newVm()
        vm.newTabWithText("shared")           // intent handled before DataStore answers
        session.gate!!.complete(Unit)
        advanceUntilIdle()
        assertThat(vm.state.value.text).isEqualTo("shared")
        assertThat(vm.state.value.tabs.map { it.title }).containsExactly("draft.txt", "untitled")
    }

    @Test
    fun openFile_twiceBeforeLoadCompletes_opensOneTab() = runTest {
        val vm = newVm(); advanceUntilIdle()
        val ref = FileRef("content://doc/twice")
        gateway.store[ref.uri] = "x".toByteArray(); gateway.names[ref.uri] = "t.txt"
        vm.openFile(ref); vm.openFile(ref)
        advanceUntilIdle()
        assertThat(vm.state.value.tabs.map { it.title }).containsExactly("t.txt")
    }

    @Test
    fun reopenWithEncoding_whenDirty_asksBeforeDiscardingEdits() = runTest {
        val vm = newVm(); advanceUntilIdle()
        val ref = FileRef("content://doc/reload")
        gateway.store[ref.uri] = "disk".toByteArray(); gateway.names[ref.uri] = "r.txt"
        vm.openFile(ref); advanceUntilIdle()
        vm.onContentChanged("my edits")
        vm.reopenWithEncoding(StandardCharsets.UTF_8); advanceUntilIdle()
        assertThat(vm.state.value.text).isEqualTo("my edits")
        assertThat(vm.state.value.pendingReload).isEqualTo(StandardCharsets.UTF_8)

        vm.reopenWithEncoding(StandardCharsets.UTF_8, discardChanges = true); advanceUntilIdle()
        assertThat(vm.state.value.text).isEqualTo("disk")
        assertThat(vm.state.value.pendingReload).isNull()
    }

    @Test
    fun cancelReload_keepsEdits_andClearsPrompt() = runTest {
        val vm = newVm(); advanceUntilIdle()
        val ref = FileRef("content://doc/reload2")
        gateway.store[ref.uri] = "disk".toByteArray(); gateway.names[ref.uri] = "r.txt"
        vm.openFile(ref); advanceUntilIdle()
        vm.onContentChanged("my edits")
        vm.reopenWithEncoding(StandardCharsets.UTF_8); advanceUntilIdle()
        vm.cancelReload()
        assertThat(vm.state.value.pendingReload).isNull()
        assertThat(vm.state.value.text).isEqualTo("my edits")
    }

    @Test
    fun recents_isOneSharedFlow_thatTracksTheStore() = runTest {
        val vm = newVm(); advanceUntilIdle()
        // Same instance every read, so composition doesn't resubscribe DataStore per recomposition.
        assertThat(vm.recents).isSameInstanceAs(vm.recents)
        val job = backgroundScope.launch { vm.recents.collect {} }
        recents.touch(tools.lunaris.texteditor.data.RecentEntry("content://r", "r.txt"))
        advanceUntilIdle()
        assertThat(vm.recents.value.map { it.uri }).contains("content://r")
        job.cancel()
    }

    private suspend fun kotlinx.coroutines.test.TestScope.openNamed(vm: EditorViewModel, uri: String, name: String, body: String = "a\nb\nc") {
        gateway.store[uri] = body.toByteArray(); gateway.names[uri] = name
        vm.openFile(FileRef(uri)); advanceUntilIdle()
    }

    @Test
    fun reopeningAClosedFile_inANewSession_restoresItsCaret() = runTest {
        val vm1 = newVm(); advanceUntilIdle()
        openNamed(vm1, "content://doc/caret", "c.txt")
        vm1.closeTab(vm1.state.value.activeTabId, cursorOffset = 3); advanceUntilIdle()

        val vm2 = newVm(); advanceUntilIdle()           // e.g. after an app restart
        openNamed(vm2, "content://doc/caret", "c.txt")
        assertThat(vm2.state.value.pendingGoToOffset).isEqualTo(3)
    }

    @Test
    fun caretRememberedOnStop_isRestoredForTheActiveTabAfterSessionRestore() = runTest {
        settings.flow.value = EditorSettings(sessionRestore = true)
        val vm1 = newVm(); advanceUntilIdle()
        openNamed(vm1, "content://doc/stop", "s.txt")
        vm1.rememberCursor(4); vm1.snapshotSession(); advanceUntilIdle()

        val vm2 = newVm(); advanceUntilIdle()
        assertThat(vm2.state.value.title).isEqualTo("s.txt")
        assertThat(vm2.state.value.pendingGoToOffset).isEqualTo(4)
    }

    @Test
    fun switchingTabs_remembersOutgoingCaret_andRestoresIncoming() = runTest {
        val vm = newVm(); advanceUntilIdle()
        openNamed(vm, "content://doc/A", "a.txt")
        val a = vm.state.value.activeTabId
        openNamed(vm, "content://doc/B", "b.txt")
        val b = vm.state.value.activeTabId
        vm.switchTab(a, outgoingCursor = 2); advanceUntilIdle()
        vm.consumeGoToOffset()
        vm.switchTab(b, outgoingCursor = 1); advanceUntilIdle()
        assertThat(vm.state.value.pendingGoToOffset).isEqualTo(2)
    }

    @Test
    fun searchHistory_isPerFile_newestFirst() = runTest {
        val vm = newVm(); advanceUntilIdle()
        val job = backgroundScope.launch { vm.searchHistory.collect {} }
        openNamed(vm, "content://doc/S1", "s1.txt")
        vm.recordSearch("foo"); vm.recordSearch("bar"); advanceUntilIdle()
        assertThat(vm.searchHistory.value).containsExactly("bar", "foo").inOrder()

        openNamed(vm, "content://doc/S2", "s2.txt")
        assertThat(vm.searchHistory.value).isEmpty()
        job.cancel()
    }

    @Test
    fun editorContent_keepsUndoAcrossTabs_untilTheTabCloses() = runTest {
        val vm = newVm()
        advanceUntilIdle()
        val first = vm.state.value.activeTabId
        val content = vm.editorContent(first, "")
        content.insert(0, 0, "typed")
        vm.onContentChanged("typed")
        vm.newTab()
        vm.editorContent(vm.state.value.activeTabId, "")

        vm.switchTab(first)
        assertThat(vm.editorContent(first, vm.state.value.text)).isSameInstanceAs(content)
        assertThat(content.canUndo()).isTrue()

        vm.closeTab(first)
        assertThat(vm.editorContent(first, "typed")).isNotSameInstanceAs(content)
    }
}
