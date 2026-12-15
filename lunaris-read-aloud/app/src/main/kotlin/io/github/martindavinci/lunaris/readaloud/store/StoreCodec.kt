package io.github.martindavinci.lunaris.readaloud.store

/** Between the store's model and Room's rows. */
internal object StoreCodec {
    private const val READY = "ready"
    private const val IMPORTING = "importing"
    private const val PARTIAL = "partial"
    private const val FAILED = "failed"

    fun statusName(status: ImportStatus): Pair<String, String?> = when (status) {
        ImportStatus.Importing -> IMPORTING to null
        ImportStatus.Ready -> READY to null
        is ImportStatus.Partial -> PARTIAL to status.reason
        is ImportStatus.Failed -> FAILED to status.reason
    }

    fun status(name: String, reason: String?): ImportStatus = when (name) {
        READY -> ImportStatus.Ready
        PARTIAL -> ImportStatus.Partial(reason.orEmpty())
        FAILED -> ImportStatus.Failed(reason.orEmpty())
        else -> ImportStatus.Importing
    }

    fun record(e: DocumentEntity) = DocumentRecord(
        id = e.id,
        title = e.title,
        format = Format.entries.firstOrNull { it.name == e.format } ?: Format.TEXT,
        uri = e.uri,
        privateFile = e.privateFile,
        fingerprint = e.fingerprint,
        lang = e.lang,
        place = if (e.section < 0) null else Place(e.section, e.block, e.sentence),
        status = status(e.status, e.statusReason),
        addedMillis = e.addedMillis,
        openedMillis = e.openedMillis,
    )

    fun entity(r: DocumentRecord, now: Long): DocumentEntity {
        val (name, reason) = statusName(r.status)
        return DocumentEntity(
            title = r.title, format = r.format.name, uri = r.uri, privateFile = r.privateFile,
            fingerprint = r.fingerprint, lang = r.lang, status = name, statusReason = reason,
            addedMillis = now, openedMillis = now,
        )
    }

    fun block(docId: Long, section: Int, index: Int, b: StoredBlock) = BlockEntity(
        docId = docId, variant = b.variant, section = section, idx = index, kind = b.kind.name, level = b.level,
        text = b.text, folded = SearchText.fold(b.text), anchor = b.anchor,
        sentences = b.sentences.joinToString(";") { "${it.first}-${it.last + 1}" },
    )

    fun block(e: BlockEntity) = StoredBlock(
        kind = BlockKind.entries.firstOrNull { it.name == e.kind } ?: BlockKind.PARAGRAPH,
        level = e.level,
        text = e.text,
        sentences = e.sentences.split(';').filter { it.isNotEmpty() }.map { pair ->
            val (start, end) = pair.split('-').map(String::toInt)
            start until end
        },
        variant = e.variant,
        anchor = e.anchor,
    )

    fun bookmark(e: BookmarkEntity) = Bookmark(e.id, e.docId, Place(e.section, e.block, e.sentence), e.text, e.createdMillis)
}
