package com.unciv.logic.map.tile

import com.unciv.Constants
import com.unciv.logic.city.City
import com.unciv.logic.civilization.Civilization
import com.unciv.models.stats.Stats
import com.unciv.testing.BaseTestRunner
import com.unciv.testing.TestGame
import com.unciv.ui.components.extensions.toPercent
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(BaseTestRunner::class)
class TileStatFunctionsTest {

    private fun assertStatsEqual(expected: Stats, actual: Stats) {
        assertTrue("Expected $expected but was $actual", expected.equals(actual))
    }

    private fun expectedFromBreakdown(tile: Tile, city: City?, civ: Civilization?): Stats {
        val breakdown = tile.stats.getTileStatsBreakdown(city, civ)
        val improvement = tile.getUnpillagedImprovement()
        val road = tile.getUnpillagedRoad()
        val pct = tile.stats.getTilePercentageStats(civ, city)
        val total = Stats()
        for ((cause, stats) in breakdown) {
            val category = when (cause) {
                improvement -> TileStatFunctions.TilePercentageCategory.Improvement
                road.name -> TileStatFunctions.TilePercentageCategory.Road
                else -> TileStatFunctions.TilePercentageCategory.Terrain
            }
            for ((stat, value) in pct[category]!!)
                stats[stat] *= value.toPercent()
            total.add(stats)
        }
        return total
    }

    @Test
    fun `getTileStats matches breakdown with percentage bonuses, minimum stats, and golden age`() {
        val game = TestGame().apply { makeHexagonalMap(2) }
        val civ = game.addCiv()
        civ.tech.addTechnology("Mining")
        civ.tech.addTechnology("The Wheel")
        civ.tech.addTechnology("Bronze Working")

        val cityTile = game.setTileTerrain(com.unciv.logic.map.HexCoord.Zero, Constants.desert)
        val city = game.addCity(civ, cityTile)

        val tile = game.setTileTerrain(com.unciv.logic.map.HexCoord(1, 0), Constants.plains)
        tile.addTerrainFeature(Constants.hill)
        tile.setTileResource("Iron")
        tile.setImprovement("Mine")
        tile.setRoadStatus(RoadStatus.Road, civ)

        val bonusBuilding = game.createBuilding(
            "[+1 Production, +1 Gold] from [Hill] tiles [in this city]",
            "[+50]% [Production] from every [Mine]",
            "[+25]% to all stats from every [Plains]"
        )
        city.cityConstructions.addBuilding(bonusBuilding)

        // Normal turn: both city center (minimum stats) and improved/roaded tile
        assertStatsEqual(expectedFromBreakdown(cityTile, city, civ), cityTile.stats.getTileStats(city, civ))
        assertStatsEqual(expectedFromBreakdown(tile, city, civ), tile.stats.getTileStats(city, civ))

        // Golden Age (+1 gold on gold-producing tiles)
        civ.goldenAges.enterGoldenAge(10)
        assertStatsEqual(expectedFromBreakdown(cityTile, city, civ), cityTile.stats.getTileStats(city, civ))
        assertStatsEqual(expectedFromBreakdown(tile, city, civ), tile.stats.getTileStats(city, civ))
    }
}
