package tools.migrationscanner

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@Serializable
data class Summary(
    @SerialName("generatedAt") val generatedAt: String,
    @SerialName("total_screens") val totalScreens: Int,
    @SerialName("compose_screens") val totalComposeScreens: Int,
    @SerialName("xml_screens") val totalXmlScreens: Int,
    @SerialName("mixed_screens") val totalMixedScreens: Int,
)

@Serializable
data class FullData(
    val summary: Summary,
    val screens: List<AggregatedScreen>,
)

@Serializable
data class AggregatedScreen(
    val screen: String,
    val status: String,
    val xmlFiles: List<String>,
    val composeFiles: List<String>,
    val customViews: Int,
    val navigationTargets: String?,
    val complexityScore: Double,
    val migratedBy: String?,
    val migrationDate: String?,
    val testsAdded: Int,
)

class MigrationAggregator {

    private val json = Json { prettyPrint = true }

    fun aggregate(
        scanDir: File,
        outputFile: File,
    ) {

        if (!scanDir.exists()) {
            println("No scan-results directory found at: ${scanDir.absolutePath}")
            return
        }
        var totalScreens = 0
        var totalXmlScreens = 0
        var totalComposeScreens = 0
        var totalMixedScreens = 0

        // Allow for multiple files, they just need to be named 'screens*'
        val inputFiles = scanDir.listFiles { f ->
            f.name != "screens_aggregated.json" &&
                    f.name.startsWith("screens")
        }

        val rawScreens: List<ScreenInfo> = inputFiles?.flatMap { inputFile ->
            json.decodeFromString<List<ScreenInfo>>(inputFile!!.readText())
        } ?: emptyList()
        val aggregated = rawScreens.associate { raw ->

            val xmlCount = raw.xmlFiles.size
            val composeFiles = raw.composeFiles.size
            totalScreens += 1 // or more?

            when {
                raw.xmlFiles.isEmpty() -> totalComposeScreens += composeFiles
                raw.composeFiles.isEmpty() -> totalXmlScreens += xmlCount
                else -> totalMixedScreens += 1 // or more?
            }

            raw.screen to AggregatedScreen(
                screen = raw.screen,
                status = raw.status,
                xmlFiles = raw.xmlFiles,
                composeFiles = raw.composeFiles,
                customViews = raw.customViews,
                navigationTargets = null, // TODO fix mapping
                complexityScore = raw.complexityScore,
                migratedBy = raw.migratedBy,
                migrationDate = raw.migrationDate,
                testsAdded = raw.testsAdded,
            )
        }

        val finalData = FullData(
            summary = Summary(
                generatedAt = LocalDateTime
                    .now().truncatedTo(ChronoUnit.SECONDS)
                    .atZone(ZoneId.systemDefault())
                    .format(
                        DateTimeFormatter.ISO_INSTANT
                    ),
                totalScreens = totalScreens,
                totalComposeScreens = totalComposeScreens,
                totalXmlScreens = totalXmlScreens,
                totalMixedScreens = totalMixedScreens,
            ),
            screens = aggregated.values.toList()
        )

        outputFile.writeText(json.encodeToString(finalData))
    }
}

fun main() {
    val root = File("${System.getProperty("user.dir")}/../..")
    val scanDir = File(root, "build/scan-results")
    val outputFile = File(scanDir, "screens_aggregated.json")
    MigrationAggregator().aggregate(scanDir, outputFile)

    println("Migration aggregation complete.\nResults written to ${outputFile}")

}