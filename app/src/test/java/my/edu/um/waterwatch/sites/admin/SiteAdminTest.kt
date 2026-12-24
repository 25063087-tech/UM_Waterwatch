package my.edu.um.waterwatch.sites.admin

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import my.edu.um.waterwatch.core.data.AdminWrite
import my.edu.um.waterwatch.core.model.SchemaFixtures
import my.edu.um.waterwatch.core.model.Site
import my.edu.um.waterwatch.core.model.SiteCondition
import my.edu.um.waterwatch.core.model.WaterBody
import my.edu.um.waterwatch.sites.WaterBodyRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** FR6.1: validation, what is written, and the admin's screen state. */
@OptIn(ExperimentalCoroutinesApi::class)
class SiteAdminTest {
    private val site = SchemaFixtures.site.copy(condition = SiteCondition.WATCH, conditionObservationCount = 4)
    private val form = SiteForm.of(site)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `an untouched form gives back the same site`() {
        assertEquals(site, form.applyTo(site))
        assertTrue(changedFields(site, form.applyTo(site)!!).isEmpty())
    }

    @Test
    fun `invalid values are refused`() {
        val invalid = listOf(
            form.copy(name = "  "),
            form.copy(name = "x".repeat(SITE_NAME_LIMIT + 1)),
            form.copy(description = "x".repeat(SITE_DESCRIPTION_LIMIT + 1)),
            form.copy(waterBodyId = ""),
            form.copy(latitude = ""),
            form.copy(latitude = "90.1"),
            form.copy(latitude = "NaN"),
            form.copy(latitude = "3.12.1"),
            form.copy(longitude = "-180.5"),
            form.copy(longitude = "1e2"),
        )
        invalid.forEach { assertNull(it.toString(), it.applyTo(site)) }
    }

    @Test
    fun `edges, spaces and a decimal comma are accepted`() {
        val edited = form.copy(name = " Jetty ", latitude = "-90", longitude = " 101,5 ").applyTo(site)!!
        assertEquals("Jetty", edited.name)
        assertEquals(-90.0, edited.position.latitude, 0.0)
        assertEquals(101.5, edited.position.longitude, 0.0)
    }

    @Test
    fun `only changed fields are written, never the condition`() {
        val edited = form.copy(name = "New name", active = false).applyTo(site)!!
        assertEquals(mapOf("name" to "New name", "active" to false), changedFields(site, edited))
        assertTrue(changedFields(site, site.copy(condition = SiteCondition.CONCERN)).isEmpty())
    }

    @Test
    fun `the form says how far the site moves`() {
        assertEquals(0, metresMoved(site, site))
        // 0.001 degrees of latitude is about 111 m.
        val north = form.copy(latitude = (site.position.latitude + 0.001).toString()).applyTo(site)!!
        assertEquals(111.0, metresMoved(site, north).toDouble(), 1.0)
    }

    @Test
    fun `sites are listed by name, hidden ones too`() {
        val hidden = site.copy(id = "a", name = "Anak Air Batu", active = false)
        val vm = viewModel(FakeSites(site, hidden))
        assertEquals(listOf(hidden, site), vm.uiState.value.sites)
        assertEquals(listOf(SchemaFixtures.waterBody), vm.uiState.value.waterBodies)
    }

    @Test
    fun `a list that cannot be loaded says so and can be retried`() {
        val repository = FakeSites(site).apply { fail = true }
        val vm = viewModel(repository)
        assertTrue(vm.uiState.value.failed)
        repository.fail = false
        vm.reload()
        assertEquals(listOf(site), vm.uiState.value.sites)
    }

    @Test
    fun `a valid change is saved once and closes the form`() {
        val repository = FakeSites(site).apply { gate = CompletableDeferred() }
        val vm = viewModel(repository)
        vm.open(site)
        assertFalse("nothing changed yet", vm.uiState.value.edit!!.canSave)
        vm.change { copy(name = "") }
        vm.save()
        assertTrue(repository.saves.isEmpty())
        vm.change { copy(name = "Kayak jetty") }
        vm.save()
        vm.save()
        vm.change { copy(name = "Too late") }
        vm.close()
        assertNotNull(vm.uiState.value.edit)
        repository.gate!!.complete(Unit)
        assertEquals(listOf(site to site.copy(name = "Kayak jetty")), repository.saves)
        assertNull(vm.uiState.value.edit)
        assertEquals("Kayak jetty", vm.uiState.value.saved)
    }

    @Test
    fun `a refused save keeps what was typed`() {
        val vm = viewModel(FakeSites(site).apply { result = AdminWrite.DENIED })
        vm.open(site)
        vm.change { copy(name = "Kayak jetty") }
        vm.save()
        val edit = vm.uiState.value.edit!!
        assertEquals(AdminWrite.DENIED, edit.error)
        assertEquals("Kayak jetty", edit.form.name)
        assertTrue(edit.canSave)
    }

    private fun viewModel(sites: SiteAdminRepository) = SiteAdminViewModel(sites, object : WaterBodyRepository {
        override suspend fun getWaterBodies(): List<WaterBody> = listOf(SchemaFixtures.waterBody)
    })

    private class FakeSites(vararg sites: Site) : SiteAdminRepository {
        private val stored = MutableStateFlow(sites.toList())
        val saves = mutableListOf<Pair<Site, Site>>()
        var result = AdminWrite.SAVED
        var fail = false
        var gate: CompletableDeferred<Unit>? = null

        override fun observeSites(): Flow<List<Site>> = if (fail) flow { error("refused") } else stored

        override suspend fun save(before: Site, after: Site): AdminWrite {
            saves += before to after
            gate?.await()
            return result
        }
    }
}
