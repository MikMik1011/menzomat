package st.misa.menzomat.card.domain.profile

import st.misa.menzomat.card.domain.model.Faculty
import st.misa.menzomat.card.domain.model.MealSchedule
import st.misa.menzomat.card.domain.model.StudentCard
import st.misa.menzomat.core.domain.desfire.Aid
import st.misa.menzomat.core.domain.desfire.CardDump

/**
 * Knows how one university lays out its card. Pure: no I/O, so the same [CardDump] can be
 * scored and decoded by any number of profiles.
 */
interface CardProfile {
    /** Stable identifier; persisted in settings. */
    val id: String
    val displayName: String
    val shortName: String

    /** The DESFire applications that tell this card from others; a tapped card opens the app only if it has one of them. */
    val applicationIds: Set<Aid>

    /** When the canteens of this card serve each meal; null when unknown, and the widget then uses [MealSchedule.DEFAULT]. */
    val mealSchedule: MealSchedule? get() = null

    /** Whether meals left at the end of a month still count through the next one (see `mealsToday`). */
    val carriesMealsOver: Boolean get() = false

    /**
     * Whether what was not bought in time expires every ten days: from the 11th and the 21st, left to buy is at most
     * the days from then to the end of the month.
     */
    val hasTenDayPeriods: Boolean get() = false

    /** The faculty with this number on the card, with its key when it is a known one. */
    fun faculty(id: Int): Faculty = Faculty(id)

    /** The day of the month from which next month's meals are sold; null when unknown or not sold ahead (see `nextMonthMeals`). */
    val nextMonthOnSaleFrom: Int? get() = null

    /** 0 means "not this card"; higher is a more confident match (max 100). */
    fun score(dump: CardDump): Int

    /** Tolerant: never throws on unexpected bytes. A bad field becomes null plus a warning. */
    fun decode(dump: CardDump): StudentCard

    /**
     * [dump] with the holder's national id blanked; everything [decode] reads stays as it was. The exception is a
     * name file that is damaged or has a digit in a name: there the id cannot be told apart, so both names go too.
     */
    fun withoutNationalId(dump: CardDump): CardDump
}
