import Foundation
import CoreLocation

final class WeatherService: NSObject, CLLocationManagerDelegate {
    var onUpdate: ((String) -> Void)?
    private let locationManager = CLLocationManager()
    private var hasRequestedLocation = false

    override init() {
        super.init()
        locationManager.delegate = self
        locationManager.desiredAccuracy = kCLLocationAccuracyKilometer
    }

    func start() {
        guard CLLocationManager.locationServicesEnabled() else {
            onUpdate?("Включите геолокацию")
            return
        }
        let status: CLAuthorizationStatus
        if #available(iOS 14.0, *) {
            status = locationManager.authorizationStatus
        } else {
            status = CLLocationManager.authorizationStatus()
        }
        switch status {
        case .authorizedAlways, .authorizedWhenInUse:
            locationManager.requestLocation()
        case .notDetermined:
            guard !hasRequestedLocation else { return }
            hasRequestedLocation = true
            locationManager.requestWhenInUseAuthorization()
        case .denied, .restricted:
            onUpdate?("Разрешите геолокацию в Настройках")
        @unknown default:
            onUpdate?("Погода недоступна")
        }
    }

    func locationManager(_ manager: CLLocationManager, didChangeAuthorization status: CLAuthorizationStatus) {
        if status == .authorizedAlways || status == .authorizedWhenInUse {
            manager.requestLocation()
        } else if status == .denied || status == .restricted {
            onUpdate?("Разрешите геолокацию в Настройках")
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let location = locations.last else {
            onUpdate?("Не удалось определить место")
            return
        }
        fetchWeather(latitude: location.coordinate.latitude, longitude: location.coordinate.longitude)
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        onUpdate?("Не удалось получить координаты")
    }

    private func fetchWeather(latitude: Double, longitude: Double) {
        var components = URLComponents(string: "https://api.open-meteo.com/v1/forecast")!
        components.queryItems = [
            URLQueryItem(name: "latitude", value: String(latitude)),
            URLQueryItem(name: "longitude", value: String(longitude)),
            URLQueryItem(name: "current", value: "temperature_2m,weather_code,wind_speed_10m"),
            URLQueryItem(name: "timezone", value: "auto")
        ]
        guard let url = components.url else {
            onUpdate?("Погода недоступна")
            return
        }
        URLSession.shared.dataTask(with: url) { [weak self] data, _, error in
            guard error == nil, let data = data,
                  let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
                  let current = json["current"] as? [String: Any],
                  let temperature = current["temperature_2m"] as? NSNumber,
                  let code = current["weather_code"] as? NSNumber else {
                DispatchQueue.main.async { self?.onUpdate?("Не удалось загрузить погоду") }
                return
            }
            let condition = Self.description(for: code.intValue)
            let value = "\(Int(temperature.doubleValue.rounded()))° · \(condition)"
            DispatchQueue.main.async { self?.onUpdate?(value) }
        }.resume()
    }

    private static func description(for code: Int) -> String {
        switch code {
        case 0: return "ясно"
        case 1: return "преимущественно ясно"
        case 2: return "переменная облачность"
        case 3: return "облачно"
        case 45, 48: return "туман"
        case 51, 53, 55: return "морось"
        case 56, 57: return "ледяная морось"
        case 61, 63, 65: return "дождь"
        case 66, 67: return "ледяной дождь"
        case 71, 73, 75, 77: return "снег"
        case 80, 81, 82: return "ливень"
        case 85, 86: return "снегопад"
        case 95, 96, 99: return "гроза"
        default: return "погодные условия"
        }
    }
}
