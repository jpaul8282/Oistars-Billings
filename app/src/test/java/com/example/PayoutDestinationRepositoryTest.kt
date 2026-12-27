package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.PayoutDestinationEntity
import com.example.data.local.PayoutEntity
import com.example.data.repository.BillingRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PayoutDestinationRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: BillingRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BillingRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun destination(
        id: String,
        label: String,
        account: String = "NL43 INGB 0006 3721 46",
        type: String = "SEPA_BANK",
        bankName: String = "ING Bank N.V.",
        bic: String = "INGBNL2A",
        recipientName: String = "Oistars International B.V."
    ) = PayoutDestinationEntity(
        id = id,
        label = label,
        type = type,
        recipientName = recipientName,
        bankName = bankName,
        account = account,
        bic = bic
    )

    @Test
    fun `first saved destination becomes the default automatically`() = runBlocking {
        repository.savePayoutDestination(destination("PDST-1", "Main ING"), makeDefault = false)

        val saved = repository.allPayoutDestinations.first()
        assertEquals(1, saved.size)
        assertTrue(saved.single().isDefault)
        assertEquals("PDST-1", repository.getDefaultPayoutDestination()?.id)
    }

    @Test
    fun `making a new destination default clears the previous default`() = runBlocking {
        repository.savePayoutDestination(destination("PDST-1", "Main ING"), makeDefault = false)
        repository.savePayoutDestination(
            destination("PDST-2", "ABN AMRO", account = "NL91 ABNA 0417 1643 00", bankName = "ABN AMRO Bank", bic = "ABNANL2A"),
            makeDefault = true
        )

        val saved = repository.allPayoutDestinations.first()
        assertEquals(2, saved.size)
        assertEquals(1, saved.count { it.isDefault })
        assertEquals("PDST-2", saved.first { it.isDefault }.id)
        assertEquals("PDST-2", repository.getDefaultPayoutDestination()?.id)
    }

    @Test
    fun `editing the default destination keeps it default and does not duplicate`() = runBlocking {
        repository.savePayoutDestination(destination("PDST-1", "Main ING"), makeDefault = false)

        val edited = destination("PDST-1", "Main ING (renamed)")
        repository.savePayoutDestination(edited, makeDefault = false)

        val saved = repository.allPayoutDestinations.first()
        assertEquals(1, saved.size)
        assertEquals("Main ING (renamed)", saved.single().label)
        assertTrue(saved.single().isDefault)
    }

    @Test
    fun `setDefault moves the default badge to the chosen destination`() = runBlocking {
        repository.savePayoutDestination(destination("PDST-1", "Main ING"), makeDefault = false)
        val second = destination("PDST-2", "PayPal", type = "PAYPAL", account = "finance@example.com", bankName = "PayPal Business", bic = "PAYPAL")
        repository.savePayoutDestination(second, makeDefault = false)

        repository.setDefaultPayoutDestination(second)

        val saved = repository.allPayoutDestinations.first()
        assertEquals(1, saved.count { it.isDefault })
        assertEquals("PDST-2", repository.getDefaultPayoutDestination()?.id)
    }

    @Test
    fun `deleting the default promotes the most recently used remaining destination`() = runBlocking {
        val main = destination("PDST-1", "Main ING")
        val paypal = destination("PDST-2", "PayPal", type = "PAYPAL", account = "finance@example.com", bankName = "PayPal Business", bic = "PAYPAL")
        val savings = destination("PDST-3", "Rabobank savings", account = "NL39 RABO 0300 0652 64", bankName = "Rabobank", bic = "RABONL2U")
        repository.savePayoutDestination(main, makeDefault = false)
        repository.savePayoutDestination(paypal, makeDefault = false)
        repository.savePayoutDestination(savings, makeDefault = false)
        repository.touchPayoutDestination(paypal.id, lastUsedAt = 5_000L)
        repository.touchPayoutDestination(savings.id, lastUsedAt = 9_000L)

        repository.deletePayoutDestination(main)

        assertEquals("PDST-3", repository.getDefaultPayoutDestination()?.id)
        assertEquals(2, repository.allPayoutDestinations.first().size)
    }

    @Test
    fun `deleting a non-default destination leaves the default untouched`() = runBlocking {
        val main = destination("PDST-1", "Main ING")
        val second = destination("PDST-2", "ABN AMRO", account = "NL91 ABNA 0417 1643 00")
        repository.savePayoutDestination(main, makeDefault = false)
        repository.savePayoutDestination(second, makeDefault = false)

        repository.deletePayoutDestination(second)

        assertEquals("PDST-1", repository.getDefaultPayoutDestination()?.id)
        assertNull(repository.getPayoutDestinationById("PDST-2"))
    }

    @Test
    fun `duplicate lookup finds a saved account by rail and normalized account`() = runBlocking {
        repository.savePayoutDestination(destination("PDST-1", "Main ING"), makeDefault = false)

        val found = repository.findPayoutDestinationByAccount("SEPA_BANK", "NL43 INGB 0006 3721 46")
        assertNotNull(found)
        assertEquals("PDST-1", found?.id)
        assertNull(repository.findPayoutDestinationByAccount("PAYPAL", "NL43 INGB 0006 3721 46"))
    }

    @Test
    fun `destinations list orders default first then most recently used`() = runBlocking {
        repository.savePayoutDestination(destination("PDST-1", "Oldest"), makeDefault = false)
        repository.savePayoutDestination(
            destination("PDST-2", "Recently used", account = "NL91 ABNA 0417 1643 00"),
            makeDefault = false
        )
        repository.touchPayoutDestination("PDST-2", lastUsedAt = 9_000L)

        // PDST-1 is the default (first saved) so it stays on top even though
        // PDST-2 was used more recently.
        val ordered = repository.allPayoutDestinations.first()
        assertEquals(listOf("PDST-1", "PDST-2"), ordered.map { it.id })
    }

    @Test
    fun `payout stores a snapshot of the saved destination it was sent through`() = runBlocking {
        val main = destination("PDST-1", "Main ING")
        repository.savePayoutDestination(main, makeDefault = false)

        val saved = repository.getPayoutDestinationById("PDST-1")!!
        repository.createPayout(
            PayoutEntity(
                id = "POUT-DEST-1",
                amount = 500.0,
                destinationType = saved.type,
                destinationBank = saved.bankName,
                destinationIban = saved.account,
                destinationBic = saved.bic,
                recipientName = saved.recipientName,
                destinationId = saved.id,
                destinationLabel = saved.displayLabel
            )
        )
        repository.touchPayoutDestination(saved.id, lastUsedAt = 12_345L)

        val payout = repository.getPayoutById("POUT-DEST-1")
        assertEquals("PDST-1", payout?.destinationId)
        assertEquals("Main ING", payout?.destinationLabel)
        assertEquals(12_345L, repository.getPayoutDestinationById("PDST-1")?.lastUsedAt)

        // Deleting the destination afterwards must not rewrite payout history.
        repository.deletePayoutDestination(saved)
        val history = repository.getPayoutById("POUT-DEST-1")
        assertEquals("Main ING", history?.destinationLabel)
        assertEquals("NL43 INGB 0006 3721 46", history?.destinationIban)
    }
}

