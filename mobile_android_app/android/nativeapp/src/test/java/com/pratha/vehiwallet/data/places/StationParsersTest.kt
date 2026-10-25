package com.pratha.vehiwallet.data.places

import com.pratha.vehiwallet.domain.model.AddressParts
import com.pratha.vehiwallet.domain.model.StationAddressFormat
import org.junit.Assert.*
import org.junit.Test

/** Response shapes copied from real Photon, Nominatim and Places API (New) answers (trimmed). */
class StationParsersTest {
    private val photonReverse = """
        {"type":"FeatureCollection","features":[
          {"type":"Feature","geometry":{"type":"Point","coordinates":[73.8508144,18.5265726]},
           "properties":{"osm_type":"N","osm_id":4372631789,"osm_key":"amenity","osm_value":"fuel","name":"Bharat Petroleum",
             "street":"Jangli Maharaj Path","district":"Shivajinagar","city":"Pune","state":"Maharashtra","postcode":"411001","country":"India"}},
          {"type":"Feature","geometry":{"type":"Point","coordinates":[73.85029,18.64146]},
           "properties":{"osm_type":"W","osm_id":22,"name":"petrol pump","street":"Pune Nashik Road","locality":"Bhosari",
             "city":"pune","state":"Maharashtra","postcode":"411 026"}},
          {"type":"Feature","geometry":{"type":"Point","coordinates":[73.9,18.4]},"properties":{"osm_type":"N","osm_id":7,"postcode":"PUNE"}},
          {"type":"Feature","geometry":{"type":"Point","coordinates":[]},"properties":{"name":"No coordinates"}}
        ]}""".trimIndent()

    @Test fun photonKeepsNameStreetAreaCityStatePincodeAndOsmId() {
        val places = StationParsers.photon(photonReverse)
        assertEquals(3, places.size)
        val bpcl = places[0]
        assertEquals("Bharat Petroleum", bpcl.name)
        assertEquals("Jangli Maharaj Path", bpcl.street)
        assertEquals("Shivajinagar", bpcl.area)
        assertEquals("Pune", bpcl.city)
        assertEquals("Maharashtra", bpcl.state)
        assertEquals("411001", bpcl.pincode)
        assertEquals(18.5265726, bpcl.latitude!!, 1e-9)
        assertEquals(73.8508144, bpcl.longitude!!, 1e-9)
        assertEquals("node/4372631789", bpcl.placeId)
        assertEquals("Jangli Maharaj Path · Shivajinagar", bpcl.locality)
    }

    @Test fun photonTidiesCaseFallsBackToLocalityAndNeverInventsParts() {
        val (_, lowercase, unnamed) = StationParsers.photon(photonReverse)
        assertEquals("Petrol Pump", lowercase.name)
        assertEquals("Bhosari", lowercase.area)
        assertEquals("Pune", lowercase.city)
        assertEquals("411026", lowercase.pincode)
        assertEquals("way/22", lowercase.placeId)
        assertEquals("Fuel station", unnamed.name)
        assertEquals("", unnamed.pincode) // "PUNE" is not a PIN code
        assertEquals("", unnamed.city)
    }

    @Test fun nearestFirstAddsDistancesAndDropsDuplicates() {
        val places = StationParsers.photon(photonReverse)
        val sorted = (places + places[0]).nearestFirst(18.5204, 73.8567)
        assertEquals(3, sorted.size)
        assertEquals("Bharat Petroleum", sorted.first().name)
        assertTrue(sorted.zipWithNext().all { (a, b) -> a.distanceMeters!! <= b.distanceMeters!! })
        assertEquals(915.0, sorted.first().distanceMeters!!, 30.0)
    }

    @Test fun nominatimSearchAndAddressMapping() {
        val body = """[{"osm_type":"node","osm_id":55,"lat":"18.5203","lon":"73.8411","name":"","display_name":"HP, FC Road",
            "address":{"amenity":"HP","road":"Fergusson College Road","suburb":"Shivajinagar","city":"Pune","state":"Maharashtra","postcode":"411004"}}]"""
        val place = StationParsers.nominatimSearch(body).single()
        assertEquals("HP", place.name)
        assertEquals("Fergusson College Road", place.street)
        assertEquals("Shivajinagar", place.area)
        assertEquals("411004", place.pincode)
        assertEquals("node/55", place.placeId)
    }

    @Test fun googleNearbyMapsAddressComponentsToFormFields() {
        val body = """{"places":[{"id":"ChIJabc","displayName":{"text":"Indian Oil - Kothrud","languageCode":"en"},
            "location":{"latitude":18.5074,"longitude":73.8077},
            "addressComponents":[
              {"longText":"Paud Road","shortText":"Paud Rd","types":["route"]},
              {"longText":"Kothrud","shortText":"Kothrud","types":["sublocality_level_1","sublocality","political"]},
              {"longText":"Pune","shortText":"Pune","types":["locality","political"]},
              {"longText":"Maharashtra","shortText":"MH","types":["administrative_area_level_1","political"]},
              {"longText":"411038","shortText":"411038","types":["postal_code"]}]}]}"""
        val place = StationParsers.googleNearby(body).single()
        assertEquals("Indian Oil - Kothrud", place.name)
        assertEquals("Paud Road", place.street)
        assertEquals("Kothrud", place.area)
        assertEquals("Pune", place.city)
        assertEquals("Maharashtra", place.state)
        assertEquals("411038", place.pincode)
        assertEquals("google:ChIJabc", place.placeId)
    }

    @Test fun googleAutocompleteKeepsPredictionTextUntilResolved() {
        val body = """{"suggestions":[{"placePrediction":{"placeId":"ChIJxyz","text":{"text":"HP Petrol Pump, Baner, Pune"},
            "structuredFormat":{"mainText":{"text":"HP Petrol Pump"},"secondaryText":{"text":"Baner, Pune, Maharashtra"}},"distanceMeters":2310}},
            {"queryPrediction":{"text":{"text":"petrol pump near me"}}}]}"""
        val place = StationParsers.googleAutocomplete(body).single()
        assertEquals("HP Petrol Pump", place.name)
        assertEquals("Baner, Pune, Maharashtra", place.street)
        assertEquals(2310.0, place.distanceMeters!!, 0.0)
        assertNull(place.latitude)
        assertEquals("google:ChIJxyz", place.placeId)
    }

    @Test fun emptyOrMissingCollectionsGiveNoStations() {
        assertTrue(StationParsers.photon("""{"features":[]}""").isEmpty())
        assertTrue(StationParsers.googleNearby("{}").isEmpty())
        assertTrue(StationParsers.googleAutocomplete("{}").isEmpty())
        assertTrue(StationParsers.nominatimSearch("[]").isEmpty())
    }

    @Test fun addressFormattingSplittingAndPincodeRules() {
        assertEquals("FC Road, Shivajinagar, Pune, Maharashtra – 411005",
            StationAddressFormat.format("Shivajinagar", "Pune", "Maharashtra", "411005", "FC Road"))
        assertEquals(AddressParts("Vijayanagar", "Bengaluru", "", "560040"), StationAddressFormat.split("Vijayanagar, Bengaluru – 560040"))
        assertEquals(AddressParts("Kasarwadi", "Pimpri-Chinchwad", "Maharashtra", "411034"),
            StationAddressFormat.split("Kasarwadi, Pimpri-Chinchwad, Maharashtra – 411034"))
        assertEquals(AddressParts("Opp. bus stand, Wakad", "Pune", "Maharashtra", ""),
            StationAddressFormat.split("Opp. bus stand, Wakad, Pune, Maharashtra"))
        assertTrue(StationAddressFormat.isValidPincode("411038"))
        assertFalse(StationAddressFormat.isValidPincode("011038"))
        assertFalse(StationAddressFormat.isValidPincode("41103"))
        assertEquals("Navi Mumbai", StationAddressFormat.tidy("NAVI MUMBAI"))
        assertEquals("McDonald's Road", StationAddressFormat.tidy("McDonald's Road"))
        assertEquals("HP", StationAddressFormat.tidyName("HP"))
        assertEquals("BPCL Fuel Point", StationAddressFormat.tidyName("BPCL Fuel Point"))
        assertEquals("Petrol Pump", StationAddressFormat.tidyName("petrol pump"))
    }
}
