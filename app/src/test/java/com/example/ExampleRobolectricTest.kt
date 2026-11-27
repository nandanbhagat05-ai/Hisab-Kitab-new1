package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupManager
import com.example.data.BackupPayload
import com.example.data.CalcHistoryEntry
import com.example.data.KhataParty
import com.example.data.LedgerTransaction
import com.example.data.PartyCategory
import com.example.data.PaymentSchedule
import com.example.data.ScheduleDirection
import com.example.data.TxType
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("HisabCalc", appName)
  }

  @Test
  fun `backup manager round trips offline ledger and history data`() {
    val payload = BackupPayload(
      history = listOf(
        CalcHistoryEntry(
          id = "hist-1",
          expression = "sin(30)+10",
          result = "10.5",
          angleMode = "DEG",
          createdAtMs = 1000L,
          updatedAtMs = 1000L
        )
      ),
      parties = listOf(
        KhataParty(
          id = "party-1",
          name = "Sharma Traders",
          phone = "9876543210",
          category = PartyCategory.CUSTOMER.name,
          netBalanceCents = 50000L,
          totalGivenCents = 50000L,
          totalGotCents = 0L,
          notes = "Monthly supplies",
          createdAtMs = 1000L,
          updatedAtMs = 2000L
        )
      ),
      transactions = listOf(
        LedgerTransaction(
          id = "tx-1",
          partyId = "party-1",
          partyName = "Sharma Traders",
          txType = TxType.GAVE.name,
          amountCents = 50000L,
          category = "Supplies",
          note = "Invoice 42",
          txDateEpochMs = 1500L,
          createdAtMs = 1500L,
          updatedAtMs = 1500L
        )
      ),
      schedules = listOf(
        PaymentSchedule(
          id = "sched-1",
          title = "Shop Rent",
          partyId = null,
          partyName = null,
          amountCents = 1200000L,
          direction = ScheduleDirection.PAYABLE.name,
          frequency = "MONTHLY",
          customIntervalDays = 30L,
          startDateIso = "2026-11-01",
          nextDueDateIso = "2026-12-01",
          totalInstallments = 12L,
          paidInstallments = 1L,
          active = true,
          createdAtMs = 1000L,
          updatedAtMs = 2000L
        )
      )
    )

    val json = BackupManager.serializeToJson(payload)
    val parsed = BackupManager.parseFromJson(json)
    assertEquals(payload, parsed)
  }
}
