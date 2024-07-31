package com.cluster.pos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BinRouteConfigKtTest {

    private var mockBinRoutesConfig  = mutableListOf<BinRoutesConfig>()
    private var cardPan : String = ""
    private var amount : Double = 0.0
    @Before
    fun setup(){
        mockBinRoutesConfig = listOf(
            BinRoutesConfig(
                filterBy = 0,
                filterValue = "5061",
                routes = listOf(
                    RoutingConnectionInfo(
                        nodeName = "ISW-ISO",
                        port = "8081",
                        host = "52.255.236.290",
                        sslEnabled = true,
                        timeout = 120,
                        pinEncryption = PinEncryptionImpl(
                            mode = 1,
                            pinConfiguration = null
                        ),
                        minimumAmount = 0.0,
                        maximumAmount = 500000.0,
                        retryConfigurations = listOf(
                            RetryConfigurationImpl(
                                trigger = "91,NULL,CRASH,68,XX",
                                type = 0,
                                messageTypeIndicator = "420",
                                attempts = 1,
                                timeout = 80,
                                id = 1
                            )
                        )
                    )
                )
            ),
            BinRoutesConfig(
                filterBy = 0,
                filterValue = "5",
                routes = listOf(
                    RoutingConnectionInfo(
                        nodeName = "UP",
                        port = "8083",
                        host = "52.255.236.235",
                        sslEnabled = false,
                        timeout = 80,
                        pinEncryption = PinEncryptionImpl(
                            mode = 1,
                            pinConfiguration = null
                        ),
                        minimumAmount = 0.0,
                        maximumAmount = 500000.0,
                        retryConfigurations = listOf()
                    )
                )
            ),
            BinRoutesConfig(
                filterBy = 0,
                filterValue = "6500",
                routes = listOf(
                    RoutingConnectionInfo(
                        nodeName = "ISW-ISO",
                        port = "8081",
                        host = "52.255.236.290",
                        sslEnabled = true,
                        timeout = 120,
                        pinEncryption = PinEncryptionImpl(
                            mode = 1,
                            pinConfiguration = null
                        ),
                        minimumAmount = 0.0,
                        maximumAmount = 500000.0,
                        retryConfigurations = listOf(
                            RetryConfigurationImpl(
                                trigger = "91,NULL,CRASH,68,XX",
                                type = 0,
                                messageTypeIndicator = "420",
                                attempts = 1,
                                timeout = 80,
                                id = 1
                            )
                        )
                    )
                )
            ),
            BinRoutesConfig(
                filterBy = 1,
                filterValue = "^(?:50[067][180]|6500)(?:[0-9]{15})\$",
                routes = listOf(
                    RoutingConnectionInfo(
                        nodeName = "ISW-VERVE",
                        port = "7070",
                        host = "91.222.236.345",
                        sslEnabled = true,
                        timeout = 120,
                        pinEncryption = PinEncryptionImpl(
                            mode = 1,
                            pinConfiguration = null
                        ),
                        minimumAmount = 1000.0,
                        maximumAmount = 20000.0,
                        retryConfigurations = listOf(
                            RetryConfigurationImpl(
                                trigger = "91,NULL,CRASH,68,XX",
                                type = 0,
                                messageTypeIndicator = "420",
                                attempts = 1,
                                timeout = 80,
                                id = 1
                            )
                        )
                    )
                )
            ),
            BinRoutesConfig(
                filterBy = 1,
                filterValue = "^4[0-9]{12}(?:[0-9]{3})?\$",
                routes = listOf(
                    RoutingConnectionInfo(
                        nodeName = "ISW-VISA",
                        port = "7070",
                        host = "91.222.236.345",
                        sslEnabled = true,
                        timeout = 120,
                        pinEncryption = PinEncryptionImpl(
                            mode = 1,
                            pinConfiguration = null
                        ),
                        minimumAmount = 1000.0,
                        maximumAmount = 20000.0,
                        retryConfigurations = listOf(
                            RetryConfigurationImpl(
                                trigger = "91,NULL,CRASH,68,XX",
                                type = 0,
                                messageTypeIndicator = "420",
                                attempts = 1,
                                timeout = 80,
                                id = 1
                            )
                        )
                    )
                )
            ),BinRoutesConfig(
                filterBy = 1,
                filterValue = "^(?:5[1-5][0-9]{2}|222[1-9]|22[3-9][0-9]|2[3-6][0-9]{2}|27[01][0-9]|2720)[0-9]{12}$",
                routes = listOf(
                    RoutingConnectionInfo(
                        nodeName = "ISW-MASTERCARD",
                        port = "7071",
                        host = "91.222.236.345",
                        sslEnabled = true,
                        timeout = 120,
                        pinEncryption = PinEncryptionImpl(
                            mode = 1,
                            pinConfiguration = null
                        ),
                        minimumAmount = 0.0,
                        maximumAmount = 20000.0,
                        retryConfigurations = listOf()
                    )
                )
            ),
            BinRoutesConfig(
                filterBy = 0,
                filterValue = "5078",
                routes = listOf(
                    RoutingConnectionInfo(
                        nodeName = "ISW-ISO",
                        port = "8081",
                        host = "52.255.236.235",
                        sslEnabled = false,
                        timeout = 120,
                        pinEncryption = PinEncryptionImpl(
                            mode = 1,
                            pinConfiguration = null
                        ),
                        minimumAmount = 0.0,
                        maximumAmount = 500000.0,
                        retryConfigurations = listOf(
                            RetryConfigurationImpl(
                                trigger = "91,NULL,CRASH,68,XX",
                                type = 0,
                                messageTypeIndicator = "420",
                                attempts = 1,
                                timeout = 80,
                                id = 1
                            )
                        )
                    )
                )
            )
        ).toMutableList()
    }

    @Test
    fun `test that getCurrentlySupportedRoute return correct nodeName for given cardPan and amount`(){
        cardPan = "5061989902773640"
        amount = 6000.0

        val result = mockBinRoutesConfig.getCurrentlySupportedRoute(cardPan, amount)

        assertTrue("The length of the card pan is " ,cardPan.length >= 16)
        assertTrue(result?.minimumAmount?.rangeTo(result.maximumAmount)?.contains(amount) == true )
        assertNotNull(result)
        assertEquals("ISW-ISO", result?.nodeName)
    }

    @Test
    fun `test that getCurrentlySupportedRoute return null for empty bin route config list`(){
        mockBinRoutesConfig = emptyList<BinRoutesConfig>().toMutableList()
        cardPan = "6500989902773640"
        amount = 6000.0
        val result = mockBinRoutesConfig.getCurrentlySupportedRoute(cardPan, amount)

        assertEquals(null, result)
    }

    @Test
    fun `test that getCurrentlySupportedRoute return null for amount outside the min and max bound`(){
        cardPan = "5061989902773640"
        amount = 100000000.0

        val result = mockBinRoutesConfig.getCurrentlySupportedRoute(cardPan, amount)
        assertFalse(result?.minimumAmount?.rangeTo(result.maximumAmount)?.contains(amount) == true)
        assertNull(result)
    }

    @Test
    fun `test that getCurrentlySupportedRoute return matching nodeName for regex expression`(){
        cardPan = "4696662150860193"
        amount = 5000.00

        val result = mockBinRoutesConfig.getCurrentlySupportedRoute(cardPan, amount)

        assertNotNull(result)
        assertEquals("ISW-VISA", result?.nodeName)
    }

    @Test
    fun `test that getCurrentlySupportedRoute returns the correct nodeName even when filter value is sorted in ascending other`(){
        cardPan = "5061989902773640"
        amount = 6000.0

        val mockBinRoutesConfiguration = mockBinRoutesConfig.sortedBy { it.filterValue }
        val result = mockBinRoutesConfiguration.getCurrentlySupportedRoute(cardPan, amount)

        assertNotNull(result)
        assertEquals("ISW-ISO", result?.nodeName)
    }

}