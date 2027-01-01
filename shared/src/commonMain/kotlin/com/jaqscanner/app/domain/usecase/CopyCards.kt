package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.domain.engine.ScanEngine
import com.jaqscanner.app.domain.engine.SheetPainter
import com.jaqscanner.app.domain.model.CardKind
import com.jaqscanner.app.domain.model.CardSide
import com.jaqscanner.app.domain.model.PageEdits
import com.jaqscanner.app.domain.model.ScanFilter
import com.jaqscanner.app.domain.pdf.readJpegInfo
import com.jaqscanner.app.domain.repository.IdGenerator
import com.jaqscanner.app.domain.repository.ImageImporter
import com.jaqscanner.app.domain.repository.ImageStore

private const val CARD_SIDE = 1800

/** Puts all sides of a card on one A4 sheet. */
class CopyCards(
    private val importer: ImageImporter,
    private val engine: ScanEngine,
    private val images: ImageStore,
    private val painter: SheetPainter,
    private val ids: IdGenerator,
) {
    private fun newPath(name: String) = images.previewPath("${name}_${ids.newId()}.jpg")

    /** Finds the card in a photo. The side keeps an upright copy of the photo. */
    suspend fun findCard(photo: String, card: CardKind): CardSide {
        val upright = newPath("side")
        try {
            importer.import(photo, upright)
            val aspect = readJpegInfo(images.read(upright)).run { width.toFloat() / height }
            return CardSide(upright, card.cut(engine.detectPage(upright).takeIf { it.found }?.quad, aspect))
        } catch (e: Exception) {
            images.delete(upright)
            throw e
        }
    }

    /** Returns the image of the sheet. */
    suspend fun drawSheet(sides: List<CardSide>, card: CardKind, filter: ScanFilter): String {
        val cards = sides.map { newPath("card") }
        try {
            sides.zip(cards) { side, path -> engine.render(side.photo, path, PageEdits(quad = side.quad, quarterTurns = side.quarterTurns, filter = filter), CARD_SIDE, 95) }
            return newPath("sheet").also { sheet -> painter.paintSheet(sheet, card.placed(sides).zip(cards) { place, path -> place.copy(path = path) }) }
        } finally {
            cards.forEach(images::delete)
        }
    }
}
