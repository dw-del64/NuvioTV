package com.nuvio.tv.data.repository

import com.nuvio.tv.data.remote.api.ImdbApiParentsGuideResponse
import com.nuvio.tv.data.remote.api.ParentalGuideApi
import com.squareup.moshi.Moshi
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Response

class ParentalGuideRepositoryTest {

    private val adapter = Moshi.Builder().build().adapter(ImdbApiParentsGuideResponse::class.java)

    @Test
    fun `missing severity vote count does not invalidate guide`() = runBlocking {
        val body = adapter.fromJson(
            """
            {"parentsGuide":[
              {"category":"VIOLENCE","severityBreakdowns":[
                {"severityLevel":"none","voteCount":3},
                {"severityLevel":"mild","voteCount":10},
                {"severityLevel":"moderate","voteCount":42},
                {"severityLevel":"severe"}
              ]},
              {"category":"PROFANITY","severityBreakdowns":[
                {"severityLevel":"none","voteCount":20},
                {"severityLevel":"mild"}
              ]}
            ]}
            """.trimIndent()
        )!!
        val api = mockk<ParentalGuideApi>()
        coEvery { api.getParentsGuide("tt1985966") } returns Response.success(body)

        val result = ParentalGuideRepository(api).getParentalGuide("tt1985966")

        assertEquals("moderate", result?.violence)
        assertNull(result?.profanity)
    }

    @Test
    fun `scattered votes are hidden unless the category has enough votes`() = runBlocking {
        val body = adapter.fromJson(
            """
            {"parentsGuide":[
              {"category":"VIOLENCE","severityBreakdowns":[
                {"severityLevel":"none","voteCount":2},
                {"severityLevel":"mild","voteCount":2},
                {"severityLevel":"moderate"},
                {"severityLevel":"severe","voteCount":3}
              ]},
              {"category":"PROFANITY","severityBreakdowns":[
                {"severityLevel":"none","voteCount":2},
                {"severityLevel":"mild","voteCount":4},
                {"severityLevel":"moderate","voteCount":1},
                {"severityLevel":"severe","voteCount":1}
              ]}
            ]}
            """.trimIndent()
        )!!
        val api = mockk<ParentalGuideApi>()
        coEvery { api.getParentsGuide("tt0473584") } returns Response.success(body)

        val result = ParentalGuideRepository(api).getParentalGuide("tt0473584")

        assertNull(result?.violence)
        assertEquals("mild", result?.profanity)
    }

    @Test
    fun `ranked entries order by severity and preserve category order`() {
        val guide = ParentalGuideResult(
            nudity = "mild",
            violence = "Moderate",
            profanity = "severe",
            frightening = "moderate"
        )

        assertEquals(
            listOf(
                ParentalGuideEntry(ParentalGuideCategory.PROFANITY, "severe"),
                ParentalGuideEntry(ParentalGuideCategory.VIOLENCE, "moderate"),
                ParentalGuideEntry(ParentalGuideCategory.FRIGHTENING, "moderate"),
                ParentalGuideEntry(ParentalGuideCategory.NUDITY, "mild")
            ),
            guide.rankedEntries()
        )
    }

    @Test
    fun `empty guide has no entries`() {
        assertEquals(emptyList<ParentalGuideEntry>(), ParentalGuideResult().rankedEntries())
    }
}
