package st.misa.menzomat.card.domain.repository

import st.misa.menzomat.core.domain.desfire.CardDump

/** Told of every card read in full, once it is stored. */
fun interface CardReadListener {
    /** Must not throw: the card was read well, whatever happens here. */
    suspend fun onCardRead(dump: CardDump)
}
