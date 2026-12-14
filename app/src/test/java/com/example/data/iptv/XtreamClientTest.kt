package com.example.data.iptv

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XtreamClientTest {

    @Test
    fun explicitAuthZeroIsRejectedEvenWithFutureExpiryAndActiveStatus() {
        val decision = XtreamClient.evaluateAccount(
            authFlag = "0",
            rawStatus = "Active",
            rawExpDate = "2100000000",
            rawMaxConnections = "2",
            nowEpochSeconds = 2000000000L
        )

        assertFalse(decision.accepted)
    }

    @Test
    fun explicitAuthZeroIsRejectedWhenExpiryIsMissing() {
        val decision = XtreamClient.evaluateAccount(
            authFlag = "0",
            rawStatus = null,
            rawExpDate = null,
            rawMaxConnections = null,
            nowEpochSeconds = 2000000000L
        )

        assertFalse(decision.accepted)
    }

    @Test
    fun missingExpiryDoesNotRejectAnOtherwiseAcceptedAccount() {
        val decision = XtreamClient.evaluateAccount(
            authFlag = "1",
            rawStatus = "Active",
            rawExpDate = null,
            rawMaxConnections = "1",
            nowEpochSeconds = 2000000000L
        )

        assertTrue(decision.accepted)
        assertTrue(decision.expirationLabel == "Sans expiration")
    }
}
