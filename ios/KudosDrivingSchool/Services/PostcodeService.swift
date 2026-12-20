import Foundation

enum PostcodeService {
    private struct PostcodeResponse: Decodable {
        struct ResultData: Decodable {
            let postcode: String
            let latitude: Double
            let longitude: Double
            let admin_district: String?
            let region: String?
        }
        let status: Int
        let result: ResultData?
    }

    static func lookup(_ raw: String) async throws -> ValidatedPostcode {
        let cleaned = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: " ", with: "")
            .uppercased()
        guard cleaned.count >= 5,
              let url = URL(string: "https://api.postcodes.io/postcodes/\(cleaned)") else {
            throw NSError(domain: "Postcode", code: 400, userInfo: [NSLocalizedDescriptionKey: "Enter a valid UK postcode (e.g. B15 2TT)."])
        }

        let (data, response) = try await URLSession.shared.data(from: url)
        guard let http = response as? HTTPURLResponse, http.statusCode == 200 else {
            throw NSError(domain: "Postcode", code: 404, userInfo: [NSLocalizedDescriptionKey: "Postcode not found on postcodes.io."])
        }

        let decoded = try JSONDecoder().decode(PostcodeResponse.self, from: data)
        guard let result = decoded.result else {
            throw NSError(domain: "Postcode", code: 404, userInfo: [NSLocalizedDescriptionKey: "Invalid postcode response."])
        }

        let bhamDist = AllocationMath.haversineKm(lat1: result.latitude, lon1: result.longitude, lat2: 52.4862, lon2: -1.8904)
        let londonDist = AllocationMath.haversineKm(lat1: result.latitude, lon1: result.longitude, lat2: 51.4545, lon2: -0.1947)
        let area: ServiceArea = londonDist < bhamDist ? .southWestLondon : .birmingham

        return ValidatedPostcode(
            formattedPostcode: result.postcode,
            adminDistrict: result.admin_district ?? result.region ?? area.displayName,
            latitude: result.latitude,
            longitude: result.longitude,
            suggestedArea: area
        )
    }
}
