package com.murodai.app

import com.murodai.app.ai.orchestrator.Intent
import com.murodai.app.ai.orchestrator.IntentDetector
import org.junit.Assert.assertEquals
import org.junit.Test

class IntentDetectorTest {
    @Test fun code() = assertEquals(Intent.CODE, IntentDetector.detect("Kotlin'da funksiya yozib ber"))
    @Test fun translate() = assertEquals(Intent.TRANSLATE, IntentDetector.detect("Buni inglizchaga tarjima qil"))
    @Test fun summarize() = assertEquals(Intent.SUMMARIZE, IntentDetector.detect("Matnni qisqacha xulosa qil"))
    @Test fun chat() = assertEquals(Intent.CHAT, IntentDetector.detect("Bugun ob-havo qanday?"))
}

class IntentDetectorRegressionTest {
    @Test fun bugunIsNotBug() = assertEquals(Intent.CHAT, IntentDetector.detect("Bugun nima qilay?"))
    @Test fun codeFence() = assertEquals(Intent.CODE, IntentDetector.detect("```val x = 1```"))
}
