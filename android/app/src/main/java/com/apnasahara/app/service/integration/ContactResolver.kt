package com.apnasahara.app.service.integration

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.apnasahara.app.domain.model.EmergencyContact
import kotlin.math.max
import kotlin.math.min

data class ContactMatch(
    val name: String,
    val phoneNumber: String,
    val confidence: Float
)

class ContactResolver(
    private val context: Context
) {

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun resolveContact(
        query: String,
        fallbackContacts: List<EmergencyContact> = emptyList()
    ): ContactMatch? {
        return searchContacts(query, limit = 1, fallbackContacts = fallbackContacts).firstOrNull()
    }

    fun searchContacts(
        query: String,
        limit: Int = 5,
        fallbackContacts: List<EmergencyContact> = emptyList()
    ): List<ContactMatch> {
        val cleanedQuery = query.trim().lowercase()
        if (cleanedQuery.isEmpty()) return emptyList()

        val candidates = mutableListOf<Pair<String, String>>()

        // Include emergency contacts as high-value candidates (works even without READ_CONTACTS)
        fallbackContacts.forEach { contact ->
            candidates.add(contact.name to contact.phoneNumber)
            if (contact.relationship.isNotBlank()) {
                candidates.add("${contact.name} (${contact.relationship})" to contact.phoneNumber)
            }
        }

        if (hasContactsPermission()) {
            candidates.addAll(loadDeviceContacts())
        }

        val uniqueByPhone = LinkedHashMap<String, ContactMatch>()
        for ((name, phone) in candidates) {
            val normalizedPhone = phone.replace(Regex("[\\s-]"), "")
            if (normalizedPhone.isEmpty()) continue

            val score = calculateMatchScore(cleanedQuery, name.lowercase())
            if (score >= MIN_MATCH_THRESHOLD) {
                val existing = uniqueByPhone[normalizedPhone]
                if (existing == null || score > existing.confidence) {
                    uniqueByPhone[normalizedPhone] = ContactMatch(
                        name = name,
                        phoneNumber = phone,
                        confidence = score
                    )
                }
            }
        }

        return uniqueByPhone.values
            .sortedByDescending { it.confidence }
            .take(limit)
    }

    private fun loadDeviceContacts(): List<Pair<String, String>> {
        val results = mutableListOf<Pair<String, String>>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (nameIndex == -1 || numberIndex == -1) return results

                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIndex)?.trim().orEmpty()
                    val number = cursor.getString(numberIndex)?.trim().orEmpty()
                    if (name.isNotEmpty() && number.isNotEmpty()) {
                        results.add(name to number)
                    }
                }
            }
        } catch (_: SecurityException) {
            // Permission revoked mid-call; ignore safely
        }

        return results
    }

    private fun calculateMatchScore(query: String, target: String): Float {
        val qClean = query.lowercase().trim()
        val tClean = target.lowercase().trim()

        if (tClean == qClean) return 1.0f

        val mummaAliases = setOf("mumma", "mummy", "mom", "mamma", "मम्मा", "मम्मी", "मां", "माँ", "mother")
        val mamaAliases = setOf("mama", "mamaji", "mamu", "मामा", "मामाजी")

        val isQueryMumma = qClean in mummaAliases
        val isTargetMumma = mummaAliases.any { tClean.contains(it) }
        val isQueryMama = qClean in mamaAliases
        val isTargetMama = mamaAliases.any { tClean.contains(it) }

        if (isQueryMumma) {
            if (isTargetMumma) return 0.95f
            if (isTargetMama) return 0.0f // Explicitly prevent Mumma from matching Mama
        }

        if (isQueryMama) {
            if (isTargetMama) return 0.95f
            if (isTargetMumma) return 0.0f // Explicitly prevent Mama from matching Mumma
        }

        if (tClean.startsWith(qClean)) return 0.92f
        if (tClean.contains(qClean)) return 0.84f

        val queryTokens = qClean.split(Regex("\\s+")).filter { it.isNotBlank() }
        val targetTokens = tClean.split(Regex("[\\s()]+")).filter { it.isNotBlank() }

        var bestTokenScore = 0f
        for (qToken in queryTokens) {
            for (tToken in targetTokens) {
                val tokenScore = when {
                    tToken == qToken -> 0.9f
                    tToken.startsWith(qToken) -> 0.82f
                    else -> similarity(qToken, tToken) * 0.8f
                }
                if (tokenScore > bestTokenScore) {
                    bestTokenScore = tokenScore
                }
            }
        }

        val fullSimilarity = similarity(qClean, tClean) * 0.85f
        return max(bestTokenScore, fullSimilarity)
    }

    private fun similarity(a: String, b: String): Float {
        if (a.isEmpty() && b.isEmpty()) return 1.0f
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 0f
        val distance = levenshteinDistance(a, b)
        return (1.0f - distance.toFloat() / maxLen.toFloat()).coerceIn(0f, 1f)
    }

    private fun levenshteinDistance(lhs: String, rhs: String): Int {
        val lhsLen = lhs.length
        val rhsLen = rhs.length
        var costs = IntArray(rhsLen + 1) { it }
        for (i in 1..lhsLen) {
            val newCosts = IntArray(rhsLen + 1)
            newCosts[0] = i
            for (j in 1..rhsLen) {
                val match = if (lhs[i - 1] == rhs[j - 1]) 0 else 1
                val costReplace = costs[j - 1] + match
                val costInsert = newCosts[j - 1] + 1
                val costDelete = costs[j] + 1
                newCosts[j] = min(min(costInsert, costDelete), costReplace)
            }
            costs = newCosts
        }
        return costs[rhsLen]
    }

    companion object {
        private const val MIN_MATCH_THRESHOLD = 0.55f
    }
}
