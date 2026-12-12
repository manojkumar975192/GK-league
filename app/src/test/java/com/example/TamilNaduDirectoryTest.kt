package com.example

import com.example.data.InstitutionDirectoryEntry
import com.example.data.InstitutionDirectoryUtils
import com.example.data.InstitutionType
import com.example.data.LeaderboardFilterEngine
import com.example.data.LeaderboardFilterState
import com.example.data.MonthlyRanking
import com.example.data.TamilNaduDistricts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TamilNaduDirectoryTest {

    @Test
    fun all38TamilNaduDistrictsArePresentAndResolvableByAliases() {
        assertEquals(38, TamilNaduDistricts.ALL_38.size)
        assertEquals(38, TamilNaduDistricts.ALL_38.map { it.englishName }.toSet().size)
        assertEquals(38, TamilNaduDistricts.ALL_38.map { it.tamilName }.toSet().size)

        assertEquals("Tiruchirappalli", TamilNaduDistricts.findByName("Trichy")?.englishName)
        assertEquals("Thoothukudi", TamilNaduDistricts.findByName("Tuticorin")?.englishName)
        assertEquals("Nilgiris", TamilNaduDistricts.findByName("Ooty")?.englishName)
        assertEquals("Viluppuram", TamilNaduDistricts.findByName("Villupuram")?.englishName)
        assertEquals("Madurai", TamilNaduDistricts.findByName("மதுரை")?.englishName)
        assertNull(TamilNaduDistricts.findByName("UnknownPlace"))
    }

    @Test
    fun bundledJsonlCatalogCoversAll38DistrictsWithSchoolsAndColleges() {
        val assetFile = listOf(
            File("src/main/assets/tn_institutions.jsonl"),
            File("app/src/main/assets/tn_institutions.jsonl")
        ).firstOrNull { it.exists() }
        assertNotNull("tn_institutions.jsonl asset file must exist", assetFile)

        val lines = assetFile!!.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        assertTrue("Expected at least 400 bundled TN schools & colleges, got ${lines.size}", lines.size >= 400)

        val districtsCovered = mutableSetOf<String>()
        val ids = mutableSetOf<String>()
        var schoolCount = 0
        var collegeCount = 0
        val idRegex = Regex("^[a-zA-Z0-9_\\-]+$")

        val idExtract = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"")
        val typeExtract = Regex("\"type\"\\s*:\\s*\"([^\"]+)\"")
        val distExtract = Regex("\"district\"\\s*:\\s*\"([^\"]+)\"")

        for (line in lines) {
            val id = idExtract.find(line)?.groupValues?.get(1).orEmpty()
            val type = typeExtract.find(line)?.groupValues?.get(1).orEmpty()
            val district = distExtract.find(line)?.groupValues?.get(1).orEmpty()
            assertTrue("Invalid docId: $id", id.isNotBlank() && idRegex.matches(id))
            assertTrue("Duplicate docId: $id", ids.add(id))
            assertTrue("Unknown TN district in asset: $district", TamilNaduDistricts.isValidDistrict(district))
            districtsCovered.add(TamilNaduDistricts.findByName(district)!!.englishName)
            when (type) {
                InstitutionType.SCHOOL -> schoolCount++
                InstitutionType.COLLEGE -> collegeCount++
                else -> throw AssertionError("Unexpected institution type: $type")
            }
        }

        assertEquals(38, districtsCovered.size)
        assertTrue("Expected schools in catalog", schoolCount >= 150)
        assertTrue("Expected colleges in catalog", collegeCount >= 150)
    }

    @Test
    fun institutionDeduplicationAndDeterministicIdsWorkAcrossSpacingAndCase() {
        val id1 = InstitutionDirectoryUtils.buildInstitutionId("Chennai", "Anna University, Guindy")
        val id2 = InstitutionDirectoryUtils.buildInstitutionId("chennai", "  anna   university guindy ")
        assertEquals(id1, id2)
        assertTrue(Regex("^[a-zA-Z0-9_\\-]+$").matches(id1))

        val existing = listOf(
            InstitutionDirectoryEntry(
                institutionId = id1,
                name = "Anna University, Guindy",
                type = InstitutionType.COLLEGE,
                district = "Chennai",
                normalizedKey = InstitutionDirectoryUtils.buildNormalizedKey("Chennai", "Anna University, Guindy")
            )
        )
        val duplicate = InstitutionDirectoryUtils.findDuplicate(existing, "Chennai", "ANNA UNIVERSITY GUINDY")
        assertNotNull(duplicate)
        assertEquals(id1, duplicate!!.institutionId)
    }

    @Test
    fun leaderboardFilterEngineComputesDualFilteredAndOverallStateRanksAccurately() {
        val directory = listOf(
            InstitutionDirectoryEntry(
                institutionId = "inst_tn_madurai_1",
                name = "American College, Madurai",
                type = InstitutionType.COLLEGE,
                district = "Madurai"
            ),
            InstitutionDirectoryEntry(
                institutionId = "inst_tn_chennai_1",
                name = "Loyola College, Chennai",
                type = InstitutionType.COLLEGE,
                district = "Chennai"
            )
        )
        val directoryIndex = LeaderboardFilterEngine.buildNameToDistrictIndex(directory)

        val statewideList = listOf(
            MonthlyRanking(uid = "u1", studentName = "Arun", schoolName = "Loyola College, Chennai", district = "Chennai", institutionType = InstitutionType.COLLEGE, monthlyScore = 500),
            MonthlyRanking(uid = "u2", studentName = "Bala", schoolName = "American College, Madurai", district = null, institutionType = null, monthlyScore = 450), // legacy doc without explicit district!
            MonthlyRanking(uid = "u3", studentName = "Chitra", schoolName = InstitutionType.GOVT_EXAM_ASPIRANT_NAME, district = "Madurai", institutionType = InstitutionType.GOVT_ASPIRANT, monthlyScore = 420),
            MonthlyRanking(uid = "u4", studentName = "Deepa", schoolName = "American College, Madurai", district = "Madurai", institutionType = InstitutionType.COLLEGE, monthlyScore = 390),
            MonthlyRanking(uid = "u5", studentName = "Ezhil", schoolName = InstitutionType.GOVT_EXAM_ASPIRANT_NAME, district = "Chennai", institutionType = InstitutionType.GOVT_ASPIRANT, monthlyScore = 350)
        )
        val rankedInput = statewideList.mapIndexed { idx, item -> (idx + 1) to item }

        // 1. Filter by Madurai district: should match u2 (legacy inferred!), u3, u4 with filtered ranks 1, 2, 3 and state ranks 2, 3, 4
        val maduraiOnly = LeaderboardFilterEngine.applyFilters(
            rankedEntries = rankedInput,
            filter = LeaderboardFilterState(selectedDistrict = "Madurai"),
            directoryByNormalizedName = directoryIndex,
            studentNameOf = { it.studentName },
            schoolNameOf = { it.schoolName },
            districtOf = { it.district },
            institutionTypeOf = { it.institutionType }
        )
        assertEquals(listOf("u2", "u3", "u4"), maduraiOnly.map { it.item.uid })
        assertEquals(listOf(1, 2, 3), maduraiOnly.map { it.filteredRank })
        assertEquals(listOf(2, 3, 4), maduraiOnly.map { it.overallStateRank })

        // 2. Filter by Government Exam Aspirant only: should match u3 (#1 filtered, #3 state) & u5 (#2 filtered, #5 state)
        val aspirantsOnly = LeaderboardFilterEngine.applyFilters(
            rankedEntries = rankedInput,
            filter = LeaderboardFilterState(govtAspirantOnly = true),
            directoryByNormalizedName = directoryIndex,
            studentNameOf = { it.studentName },
            schoolNameOf = { it.schoolName },
            districtOf = { it.district },
            institutionTypeOf = { it.institutionType }
        )
        assertEquals(listOf("u3", "u5"), aspirantsOnly.map { it.item.uid })
        assertEquals(listOf(1, 2), aspirantsOnly.map { it.filteredRank })
        assertEquals(listOf(3, 5), aspirantsOnly.map { it.overallStateRank })

        // 3. Combined filter: Madurai + American College, Madurai -> u2 (#1 filtered, #2 state) & u4 (#2 filtered, #4 state)
        val collegeInMadurai = LeaderboardFilterEngine.applyFilters(
            rankedEntries = rankedInput,
            filter = LeaderboardFilterState(
                selectedDistrict = "Madurai",
                selectedInstitution = "American College, Madurai"
            ),
            directoryByNormalizedName = directoryIndex,
            studentNameOf = { it.studentName },
            schoolNameOf = { it.schoolName },
            districtOf = { it.district },
            institutionTypeOf = { it.institutionType }
        )
        assertEquals(listOf("u2", "u4"), collegeInMadurai.map { it.item.uid })
        assertEquals(listOf(1, 2), collegeInMadurai.map { it.filteredRank })
        assertEquals(listOf(2, 4), collegeInMadurai.map { it.overallStateRank })
    }
}
