package st.misa.menzomat.card.domain.repository

import st.misa.menzomat.core.domain.desfire.CardDump

/** Told of every card read in full, once it is stored. */
fun interface CardReadListener {
    /**
     * Runs apart from the read, which neither waits for it nor fails with it, and goes on when a newer card is read. It
     * is called in the order the cards were read, but does not wait for the call before it to finish.
     */
    suspend fun onCardRead(dump: CardDump)
}
