package st.misa.menzomat.card.presentation

import st.misa.menzomat.card.data.profile.studentcenter.StudentCenters
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ProfileNameTest {
    @Test
    fun `every student center has a name in the resources`() {
        StudentCenters.all.forEach { assertNotNull(knownProfileName(it.profileId), "no name resource for ${it.profileId}") }
    }

    @Test
    fun `a profile the resources do not know keeps its own name`() {
        assertNull(knownProfileName("somewhere-else"))
    }
}
