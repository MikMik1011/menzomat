package st.misa.menzomat.card.presentation

import kotlin.test.Test
import kotlin.test.assertEquals

class BugReportTest {

    private val labels = BugReportLabels(university = "University", faculty = "Faculty", description = "Bug description")

    @Test
    fun `a general report leaves every line for the user to fill in`() {
        assertEquals("University: \nFaculty: \nBug description:\n", bugReportForm(labels))
    }

    @Test
    fun `an unknown faculty is filled in by number with room for its name`() {
        assertEquals(
            "University: Novi Sad\nFaculty: 7 ()\nBug description:\n",
            bugReportForm(labels, university = "Novi Sad", facultyId = 7),
        )
    }
}
