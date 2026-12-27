package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.data.local.ClientEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.PayoutDestinationEntity
import com.example.data.local.PayoutEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.model.InvoiceItem
import com.example.data.model.InvoiceItemSerializer
import com.example.data.model.InvoiceStatus
import kotlinx.coroutines.flow.Flow

class BillingRepository(
    private val database: AppDatabase,
    val invoiceRepository: InvoiceRepository = InvoiceRepository(database)
) {
    private val clientDao = database.clientDao()
    private val invoiceDao = database.invoiceDao()
    private val subscriptionDao = database.subscriptionDao()
    private val paymentDao = database.paymentDao()
    private val payoutDao = database.payoutDao()
    private val payoutDestinationDao = database.payoutDestinationDao()

    // --- Clients ---
    val allClients: Flow<List<ClientEntity>> = clientDao.getAllClients()

    suspend fun getClientById(id: String): ClientEntity? = clientDao.getClientById(id)

    suspend fun saveClient(client: ClientEntity) {
        clientDao.insertClient(client)
    }

    suspend fun updateClient(client: ClientEntity) {
        clientDao.updateClient(client)
    }

    suspend fun deleteClient(client: ClientEntity) {
        clientDao.deleteClient(client)
    }

    // --- Invoices (delegated to InvoiceRepository) ---
    val allInvoices: Flow<List<InvoiceEntity>> = invoiceRepository.allInvoices

    suspend fun getInvoiceById(id: String): InvoiceEntity? = invoiceRepository.getInvoiceById(id)

    suspend fun saveInvoice(invoice: InvoiceEntity) {
        invoiceRepository.insertInvoice(invoice)
    }

    suspend fun updateInvoice(invoice: InvoiceEntity) {
        invoiceRepository.updateInvoice(invoice)
    }

    suspend fun deleteInvoice(invoice: InvoiceEntity) {
        invoiceRepository.deleteInvoice(invoice)
    }

    suspend fun recordPayment(
        invoice: InvoiceEntity,
        paymentAmount: Double,
        paymentMethod: String,
        transactionRef: String,
        notes: String
    ) {
        val newAmountPaid = invoice.amountPaid + paymentAmount
        val isFullyPaid = newAmountPaid >= invoice.totalAmount - 0.01
        val newStatus = if (isFullyPaid) InvoiceStatus.PAID.name else InvoiceStatus.PENDING.name
        val paidTimestamp = if (isFullyPaid) System.currentTimeMillis() else invoice.paidAt

        // 1. Update Invoice status & amountPaid
        invoiceDao.updateInvoicePaymentStatus(
            invoiceId = invoice.id,
            status = newStatus,
            paidAt = paidTimestamp,
            amountPaid = newAmountPaid
        )

        // 2. Insert Payment Record
        val payment = PaymentEntity(
            id = "PAY-${(System.currentTimeMillis() % 100000).toString().padStart(5, '0')}",
            invoiceId = invoice.id,
            clientName = invoice.clientName,
            amount = paymentAmount,
            currency = invoice.currency,
            paymentMethod = paymentMethod,
            transactionRef = transactionRef.ifBlank { "TRX-${System.currentTimeMillis() % 1000000}" },
            paymentDate = System.currentTimeMillis(),
            notes = notes
        )
        paymentDao.insertPayment(payment)
    }

    suspend fun markInvoiceAsPaid(invoice: InvoiceEntity) {
        val remaining = (invoice.totalAmount - invoice.amountPaid).coerceAtLeast(0.0)
        if (remaining > 0) {
            recordPayment(
                invoice = invoice,
                paymentAmount = remaining,
                paymentMethod = "Manual Mark as Paid",
                transactionRef = "MANUAL-${System.currentTimeMillis() % 10000}",
                notes = "Marked as fully settled directly in dashboard"
            )
        } else {
            invoiceDao.updateInvoicePaymentStatus(
                invoiceId = invoice.id,
                status = InvoiceStatus.PAID.name,
                paidAt = System.currentTimeMillis(),
                amountPaid = invoice.totalAmount
            )
        }
    }

    // --- Subscriptions ---
    val allSubscriptions: Flow<List<SubscriptionEntity>> = subscriptionDao.getAllSubscriptions()

    suspend fun saveSubscription(subscription: SubscriptionEntity) {
        subscriptionDao.insertSubscription(subscription)
    }

    suspend fun updateSubscription(subscription: SubscriptionEntity) {
        subscriptionDao.updateSubscription(subscription)
    }

    suspend fun updateSubscriptionStatus(subscriptionId: String, status: String) {
        subscriptionDao.updateSubscriptionStatus(subscriptionId, status)
    }

    suspend fun deleteSubscription(subscription: SubscriptionEntity) {
        subscriptionDao.deleteSubscription(subscription)
    }

    suspend fun generateInvoiceFromSubscription(subscription: SubscriptionEntity): InvoiceEntity {
        val items = listOf(
            InvoiceItem(
                description = "${subscription.planName} (${subscription.billingInterval.label} Retainer)",
                quantity = 1.0,
                unitPrice = subscription.amount,
                taxRate = 21.0
            )
        )
        val subtotal = items.sumOf { it.subtotal }
        val tax = items.sumOf { it.taxAmount }
        val total = subtotal + tax

        val client = clientDao.getClientById(subscription.clientId)
        val days = client?.paymentTermsDays ?: 14
        val now = System.currentTimeMillis()

        val invoice = InvoiceEntity(
            id = "INV-${(System.currentTimeMillis() % 100000).toString().padStart(5, '0')}",
            clientId = subscription.clientId,
            clientName = subscription.clientName,
            clientEmail = client?.email ?: "",
            status = InvoiceStatus.PENDING.name,
            issueDate = now,
            dueDate = now + (days.toLong() * 24 * 60 * 60 * 1000),
            currency = subscription.currency,
            itemsJson = InvoiceItemSerializer.toJson(items),
            subtotal = subtotal,
            taxTotal = tax,
            discountTotal = 0.0,
            totalAmount = total,
            amountPaid = 0.0,
            paymentTerms = "Net $days Days",
            notes = "Auto-generated recurring subscription billing for plan: ${subscription.planName}.",
            paidAt = null,
            createdAt = now
        )

        invoiceDao.insertInvoice(invoice)

        // Advance next billing date
        val advanceMs = subscription.billingInterval.months * 30L * 24 * 60 * 60 * 1000
        val updatedSub = subscription.copy(nextBillingDate = subscription.nextBillingDate + advanceMs)
        subscriptionDao.updateSubscription(updatedSub)

        return invoice
    }

    // --- Payments ---
    val allPayments: Flow<List<PaymentEntity>> = paymentDao.getAllPayments()

    suspend fun savePayment(payment: PaymentEntity) {
        paymentDao.insertPayment(payment)
    }

    // --- Payouts ---
    val allPayouts: Flow<List<PayoutEntity>> = payoutDao.getAllPayouts()
    val totalPaidOut: Flow<Double?> = payoutDao.getTotalPaidOut()
    val totalPendingPayout: Flow<Double?> = payoutDao.getTotalPendingPayout()

    suspend fun getPayoutById(id: String): PayoutEntity? = payoutDao.getPayoutById(id)

    suspend fun createPayout(payout: PayoutEntity) {
        payoutDao.insertPayout(payout)
    }

    suspend fun updatePayout(payout: PayoutEntity) {
        payoutDao.updatePayout(payout)
    }

    suspend fun deletePayout(payout: PayoutEntity) {
        payoutDao.deletePayout(payout)
    }

    suspend fun updatePayoutStatus(payoutId: String, status: String, completedAt: Long?) {
        payoutDao.updatePayoutStatus(payoutId, status, completedAt)
    }

    // --- Payout destinations (saved bank/PayPal accounts) ---
    val allPayoutDestinations: Flow<List<PayoutDestinationEntity>> =
        payoutDestinationDao.getAllDestinations()

    suspend fun getPayoutDestinationById(id: String): PayoutDestinationEntity? =
        payoutDestinationDao.getDestinationById(id)

    suspend fun getDefaultPayoutDestination(): PayoutDestinationEntity? =
        payoutDestinationDao.getDefaultDestination() ?: payoutDestinationDao.getMostRelevantDestination()

    suspend fun getPayoutDestinationCount(): Int = payoutDestinationDao.getDestinationCount()

    /** Existing destination with the same rail + normalised account, used to block duplicates. */
    suspend fun findPayoutDestinationByAccount(type: String, account: String): PayoutDestinationEntity? =
        payoutDestinationDao.findByTypeAndAccount(type, account)

    /**
     * Inserts or updates a destination while keeping the single-default
     * invariant: the first destination ever saved, or one saved with
     * [makeDefault], becomes the default and clears any previous default.
     * Editing the current default keeps it default.
     */
    suspend fun savePayoutDestination(destination: PayoutDestinationEntity, makeDefault: Boolean) {
        val isFirst = payoutDestinationDao.getDestinationCount() == 0
        val existing = payoutDestinationDao.getDestinationById(destination.id)
        val shouldBeDefault = makeDefault || isFirst || (existing?.isDefault == true)
        if (shouldBeDefault) {
            payoutDestinationDao.clearDefaultDestination()
        }
        val toSave = destination.copy(
            isDefault = shouldBeDefault,
            updatedAt = System.currentTimeMillis()
        )
        if (existing == null) {
            payoutDestinationDao.insertDestination(toSave)
        } else {
            payoutDestinationDao.updateDestination(toSave)
        }
    }

    /**
     * Deletes a destination. Payout history keeps its own bank/IBAN snapshot,
     * so deleting never rewrites past payouts. If the deleted destination was
     * the default, the most recently used remaining one is promoted.
     */
    suspend fun deletePayoutDestination(destination: PayoutDestinationEntity) {
        // Trust the stored row, not the caller's copy, for default promotion.
        val wasDefault = payoutDestinationDao.getDestinationById(destination.id)?.isDefault
            ?: destination.isDefault
        payoutDestinationDao.deleteDestinationById(destination.id)
        if (wasDefault) {
            payoutDestinationDao.getMostRelevantDestination()?.let { next ->
                payoutDestinationDao.setDefaultDestinationById(next.id)
            }
        }
    }

    suspend fun setDefaultPayoutDestination(destination: PayoutDestinationEntity) {
        payoutDestinationDao.clearDefaultDestination()
        payoutDestinationDao.setDefaultDestinationById(destination.id)
    }

    suspend fun touchPayoutDestination(destinationId: String, lastUsedAt: Long = System.currentTimeMillis()) {
        if (destinationId.isNotBlank()) {
            payoutDestinationDao.touchDestinationLastUsed(destinationId, lastUsedAt)
        }
    }

    /** Seeds the one-time default destination for upgraded installs (race-safe). */
    suspend fun seedPayoutDestinationIfAbsent(destination: PayoutDestinationEntity) {
        if (payoutDestinationDao.getDestinationCount() == 0) {
            payoutDestinationDao.insertDestinationIfAbsent(destination)
        }
    }
}
