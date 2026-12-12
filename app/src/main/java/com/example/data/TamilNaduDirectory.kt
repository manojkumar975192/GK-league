package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.security.MessageDigest

/**
 * Institution category constants matching `firestore.rules` `institutionType` & `/institutions` `type`.
 */
object InstitutionType {
    const val SCHOOL = "school"
    const val COLLEGE = "college"
    const val GOVT_ASPIRANT = "govt_aspirant"

    const val GOVT_EXAM_ASPIRANT_NAME = "அரசுத் தேர்வு பயிற்சியாளர் (Government Exam Aspirant)"
    const val GOVT_EXAM_ASPIRANT_GRADE = "அரசுத் தேர்வு"

    fun labelTamil(type: String?): String = when (type) {
        SCHOOL -> "பள்ளி"
        COLLEGE -> "கல்லூரி"
        GOVT_ASPIRANT -> "அரசுத் தேர்வு"
        else -> "கல்வி நிறுவனம்"
    }

    fun isGovtAspirant(institutionType: String?, schoolName: String?): Boolean {
        if (institutionType == GOVT_ASPIRANT) return true
        val raw = schoolName?.trim().orEmpty()
        if (raw.isEmpty()) return false
        return raw.equals(GOVT_EXAM_ASPIRANT_NAME, ignoreCase = true) ||
            raw.contains("அரசுத் தேர்வு", ignoreCase = true) ||
            raw.contains("Government Exam Aspirant", ignoreCase = true)
    }
}

/**
 * Official Tamil Nadu district entry with bilingual English + Tamil labels.
 */
data class TamilNaduDistrict(
    val englishName: String,
    val tamilName: String
) {
    fun bilingualLabel(): String = "$tamilName ($englishName)"
}

/**
 * All 38 official districts of Tamil Nadu + normalization & lookup utilities.
 */
object TamilNaduDistricts {
    val ALL_38: List<TamilNaduDistrict> = listOf(
        TamilNaduDistrict("Ariyalur", "அரியலூர்"),
        TamilNaduDistrict("Chengalpattu", "செங்கல்பட்டு"),
        TamilNaduDistrict("Chennai", "சென்னை"),
        TamilNaduDistrict("Coimbatore", "கோயம்புத்தூர்"),
        TamilNaduDistrict("Cuddalore", "கடலூர்"),
        TamilNaduDistrict("Dharmapuri", "தருமபுரி"),
        TamilNaduDistrict("Dindigul", "திண்டுக்கல்"),
        TamilNaduDistrict("Erode", "ஈரோடு"),
        TamilNaduDistrict("Kallakurichi", "கள்ளக்குறிச்சி"),
        TamilNaduDistrict("Kanchipuram", "காஞ்சிபுரம்"),
        TamilNaduDistrict("Kanyakumari", "கன்னியாகுமரி"),
        TamilNaduDistrict("Karur", "கரூர்"),
        TamilNaduDistrict("Krishnagiri", "கிருஷ்ணகிரி"),
        TamilNaduDistrict("Madurai", "மதுரை"),
        TamilNaduDistrict("Mayiladuthurai", "மயிலாடுதுறை"),
        TamilNaduDistrict("Nagapattinam", "நாகப்பட்டினம்"),
        TamilNaduDistrict("Namakkal", "நாமக்கல்"),
        TamilNaduDistrict("Nilgiris", "நீலகிரி"),
        TamilNaduDistrict("Perambalur", "பெரம்பலூர்"),
        TamilNaduDistrict("Pudukkottai", "புதுக்கோட்டை"),
        TamilNaduDistrict("Ramanathapuram", "ராமநாதபுரம்"),
        TamilNaduDistrict("Ranipet", "ராணிப்பேட்டை"),
        TamilNaduDistrict("Salem", "சேலம்"),
        TamilNaduDistrict("Sivaganga", "சிவகங்கை"),
        TamilNaduDistrict("Tenkasi", "தென்காசி"),
        TamilNaduDistrict("Thanjavur", "தஞ்சாவூர்"),
        TamilNaduDistrict("Theni", "தேனி"),
        TamilNaduDistrict("Thoothukudi", "தூத்துக்குடி"),
        TamilNaduDistrict("Tiruchirappalli", "திருச்சிராப்பள்ளி"),
        TamilNaduDistrict("Tirunelveli", "திருநெல்வேலி"),
        TamilNaduDistrict("Tirupathur", "திருப்பத்தூர்"),
        TamilNaduDistrict("Tiruppur", "திருப்பூர்"),
        TamilNaduDistrict("Tiruvallur", "திருவள்ளூர்"),
        TamilNaduDistrict("Tiruvannamalai", "திருவண்ணாமலை"),
        TamilNaduDistrict("Tiruvarur", "திருவாரூர்"),
        TamilNaduDistrict("Vellore", "வேலூர்"),
        TamilNaduDistrict("Viluppuram", "விழுப்புரம்"),
        TamilNaduDistrict("Virudhunagar", "விருதுநகர்")
    )

    private val byLowerEnglish: Map<String, TamilNaduDistrict> =
        ALL_38.associateBy { it.englishName.lowercase() }

    private val byTamil: Map<String, TamilNaduDistrict> =
        ALL_38.associateBy { it.tamilName }

    fun findByName(raw: String?): TamilNaduDistrict? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        val lower = cleaned.lowercase()
        byLowerEnglish[lower]?.let { return it }
        byTamil[cleaned]?.let { return it }
        // Support common aliases like Trichy / Tuticorin / Villupuram / Kancheepuram / Ooty
        return when (lower) {
            "trichy", "tiruchy" -> byLowerEnglish["tiruchirappalli"]
            "tuticorin" -> byLowerEnglish["thoothukudi"]
            "villupuram" -> byLowerEnglish["viluppuram"]
            "kancheepuram" -> byLowerEnglish["kanchipuram"]
            "the nilgiris", "ooty", "udhagamandalam" -> byLowerEnglish["nilgiris"]
            "kanniyakumari", "nagercoil" -> byLowerEnglish["kanyakumari"]
            "sivagangai" -> byLowerEnglish["sivaganga"]
            "tirupattur" -> byLowerEnglish["tirupathur"]
            else -> ALL_38.firstOrNull {
                it.englishName.equals(cleaned, ignoreCase = true) ||
                    it.tamilName == cleaned ||
                    it.bilingualLabel().equals(cleaned, ignoreCase = true)
            }
        }
    }

    fun tamilLabelFor(englishOrTamil: String?): String {
        val match = findByName(englishOrTamil)
        return match?.tamilName ?: englishOrTamil?.trim().orEmpty()
    }

    fun bilingualLabelFor(englishOrTamil: String?): String {
        val match = findByName(englishOrTamil)
        return match?.bilingualLabel() ?: englishOrTamil?.trim().orEmpty()
    }

    fun isValidDistrict(raw: String?): Boolean = findByName(raw) != null
}

/**
 * Firestore document schema for `/institutions/{institutionId}` (public TN Schools & Colleges Directory).
 */
@Keep
@IgnoreExtraProperties
data class InstitutionDirectoryEntry(
    @DocumentId val docId: String = "",
    val institutionId: String = "",
    val name: String = "",
    val type: String = InstitutionType.SCHOOL,
    val district: String = "",
    val normalizedKey: String = "",
    val verified: Boolean = true,
    val visibility: String = "public_institutions",
    val createdByUid: String = "",
    val createdAt: Timestamp? = null
) {
    val effectiveId: String
        get() = institutionId.ifBlank { docId }
}

/**
 * Pure normalization, duplicate-prevention, and deterministic ID utilities for TN institutions.
 */
object InstitutionDirectoryUtils {
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\u0B80-\\u0BFF]+")

    fun normalizeName(raw: String): String {
        return raw.trim().lowercase().replace(NON_ALNUM_REGEX, "")
    }

    fun buildNormalizedKey(district: String, name: String): String {
        val canonicalDistrict = TamilNaduDistricts.findByName(district)?.englishName ?: district.trim()
        val distPart = normalizeName(canonicalDistrict).take(32)
        val namePart = normalizeName(name).take(120)
        return "${distPart}::${namePart}".take(160)
    }

    fun buildInstitutionId(district: String, name: String): String {
        val canonicalDistrict = TamilNaduDistricts.findByName(district)?.englishName ?: district.trim()
        val slugDistrict = canonicalDistrict.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(20)
        val normalized = buildNormalizedKey(canonicalDistrict, name)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
            .take(6)
            .joinToString("") { "%02x".format(it) }
        return "inst_${slugDistrict.ifBlank { "tn" }}_$digest"
    }

    fun findDuplicate(
        existing: List<InstitutionDirectoryEntry>,
        district: String,
        name: String
    ): InstitutionDirectoryEntry? {
        val targetKey = buildNormalizedKey(district, name)
        return existing.firstOrNull { entry ->
            val key = entry.normalizedKey.ifBlank { buildNormalizedKey(entry.district, entry.name) }
            key == targetKey
        }
    }

    fun mergeDirectories(
        bundled: List<InstitutionDirectoryEntry>,
        remote: List<InstitutionDirectoryEntry>
    ): List<InstitutionDirectoryEntry> {
        val merged = LinkedHashMap<String, InstitutionDirectoryEntry>()
        for (item in bundled) {
            val key = item.normalizedKey.ifBlank { buildNormalizedKey(item.district, item.name) }
            if (key.isNotBlank()) merged[key] = item
        }
        for (item in remote) {
            if (item.name.isBlank() || item.district.isBlank()) continue
            val key = item.normalizedKey.ifBlank { buildNormalizedKey(item.district, item.name) }
            if (key.isNotBlank()) {
                merged[key] = item
            }
        }
        return merged.values.sortedWith(
            compareBy<InstitutionDirectoryEntry> { it.district.lowercase() }
                .thenBy { if (it.type == InstitutionType.COLLEGE) 1 else 0 }
                .thenBy { it.name.lowercase() }
        )
    }
}

/**
 * Loads the curated 38-district Tamil Nadu Schools & Colleges catalog from `assets/tn_institutions.jsonl`.
 */
object TamilNaduInstitutionAssetLoader {
    private const val TAG = "TNInstitutionsLoader"
    private const val ASSET_FILE = "tn_institutions.jsonl"

    @Volatile
    private var cachedEntries: List<InstitutionDirectoryEntry>? = null

    fun load(context: Context): List<InstitutionDirectoryEntry> {
        cachedEntries?.let { return it }
        val loaded = mutableListOf<InstitutionDirectoryEntry>()
        try {
            context.assets.open(ASSET_FILE).use { inputStream ->
                BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
                    reader.forEachLine { rawLine ->
                        val line = rawLine.trim()
                        if (line.isEmpty()) return@forEachLine
                        try {
                            val obj = JSONObject(line)
                            val id = obj.optString("id", "").trim()
                            val name = obj.optString("name", "").trim()
                            val type = obj.optString("type", InstitutionType.SCHOOL).trim()
                            val district = obj.optString("district", "").trim()
                            if (id.isNotBlank() && name.length >= 2 && district.length >= 2) {
                                loaded.add(
                                    InstitutionDirectoryEntry(
                                        docId = id,
                                        institutionId = id,
                                        name = name,
                                        type = type,
                                        district = district,
                                        normalizedKey = InstitutionDirectoryUtils.buildNormalizedKey(district, name),
                                        verified = true,
                                        visibility = "public_institutions"
                                    )
                                )
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "Skipping malformed institution row: ${e.message}")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read $ASSET_FILE: ${e.message}", e)
        }
        val result = loaded.toList()
        cachedEntries = result
        return result
    }
}

/**
 * Active filter state shared across Daily, Monthly, Top 100, and Paid Tournament leaderboards.
 */
data class LeaderboardFilterState(
    val selectedDistrict: String? = null,
    val selectedInstitution: String? = null,
    val govtAspirantOnly: Boolean = false,
    val searchQuery: String = ""
) {
    val hasFacetFilter: Boolean
        get() = !selectedDistrict.isNullOrBlank() || !selectedInstitution.isNullOrBlank() || govtAspirantOnly

    val hasAnyFilter: Boolean
        get() = hasFacetFilter || searchQuery.trim().isNotEmpty()

    val activeFilterCount: Int
        get() = (if (!selectedDistrict.isNullOrBlank()) 1 else 0) +
            (if (!selectedInstitution.isNullOrBlank()) 1 else 0) +
            (if (govtAspirantOnly) 1 else 0)
}

/**
 * A ranked leaderboard item carrying BOTH its filtered position (`filteredRank`) and
 * its original statewide rank (`overallStateRank`) computed before any filters were applied.
 */
data class DualRankedEntry<T>(
    val filteredRank: Int,
    val overallStateRank: Int,
    val item: T
)

/**
 * Pure filtering & dual-ranking engine used identically across all 4 leaderboards.
 */
object LeaderboardFilterEngine {
    /**
     * Infers a student's district when viewing legacy leaderboard documents that lack an explicit
     * `district` field, by checking the institution directory or district mentions inside `schoolName`.
     */
    fun resolveDistrict(
        explicitDistrict: String?,
        schoolName: String,
        directoryByNormalizedName: Map<String, String>
    ): String {
        val canonicalExplicit = TamilNaduDistricts.findByName(explicitDistrict)?.englishName
        if (!canonicalExplicit.isNullOrBlank()) return canonicalExplicit

        val normSchool = InstitutionDirectoryUtils.normalizeName(schoolName)
        directoryByNormalizedName[normSchool]?.let { return it }

        // Check if legacy free-text schoolName explicitly ends with or contains a TN district name
        val lowerSchool = schoolName.lowercase()
        TamilNaduDistricts.ALL_38.firstOrNull { d ->
            lowerSchool.contains(d.englishName.lowercase()) || schoolName.contains(d.tamilName)
        }?.let { return it.englishName }

        return ""
    }

    fun buildNameToDistrictIndex(directory: List<InstitutionDirectoryEntry>): Map<String, String> {
        val map = HashMap<String, String>(directory.size)
        for (entry in directory) {
            val norm = InstitutionDirectoryUtils.normalizeName(entry.name)
            if (norm.isNotEmpty() && entry.district.isNotBlank() && !map.containsKey(norm)) {
                map[norm] = entry.district
            }
        }
        return map
    }

    fun <T> applyFilters(
        rankedEntries: List<Pair<Int, T>>,
        filter: LeaderboardFilterState,
        directoryByNormalizedName: Map<String, String>,
        studentNameOf: (T) -> String,
        schoolNameOf: (T) -> String,
        districtOf: (T) -> String?,
        institutionTypeOf: (T) -> String?
    ): List<DualRankedEntry<T>> {
        val targetDistrict = TamilNaduDistricts.findByName(filter.selectedDistrict)?.englishName
        val targetInstitutionNorm = filter.selectedInstitution?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { InstitutionDirectoryUtils.normalizeName(it) }
        val query = filter.searchQuery.trim()

        val matched = rankedEntries.filter { (_, item) ->
            val sName = studentNameOf(item)
            val instName = schoolNameOf(item)
            val instType = institutionTypeOf(item)
            val resolvedDist = resolveDistrict(districtOf(item), instName, directoryByNormalizedName)

            val matchesDistrict = targetDistrict == null ||
                resolvedDist.equals(targetDistrict, ignoreCase = true)

            val matchesAspirant = !filter.govtAspirantOnly ||
                InstitutionType.isGovtAspirant(instType, instName)

            val matchesInstitution = targetInstitutionNorm == null ||
                InstitutionDirectoryUtils.normalizeName(instName) == targetInstitutionNorm ||
                instName.equals(filter.selectedInstitution.orEmpty().trim(), ignoreCase = true)

            val matchesQuery = query.isEmpty() ||
                sName.contains(query, ignoreCase = true) ||
                instName.contains(query, ignoreCase = true) ||
                resolvedDist.contains(query, ignoreCase = true) ||
                TamilNaduDistricts.tamilLabelFor(resolvedDist).contains(query, ignoreCase = true)

            matchesDistrict && matchesAspirant && matchesInstitution && matchesQuery
        }

        return matched.mapIndexed { idx, (overallRank, item) ->
            DualRankedEntry(
                filteredRank = idx + 1,
                overallStateRank = overallRank,
                item = item
            )
        }
    }
}
