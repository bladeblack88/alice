import UIKit

final class ViewController: UIViewController {
    private let assistant = VoiceAssistant()
    private let weatherService = WeatherService()
    private let clockLabel = UILabel()
    private let dateLabel = UILabel()
    private let greetingLabel = UILabel()
    private let statusLabel = UILabel()
    private let transcriptLabel = UILabel()
    private let orbButton = UIButton(type: .custom)
    private let weatherValueLabel = UILabel()
    private let musicValueLabel = UILabel()
    private let listeningHintLabel = UILabel()
    private var assistantIsListening = false
    private var currentWeatherText = "Погода ещё загружается"
    private var clockTimer: Timer?

    override func viewDidLoad() {
        super.viewDidLoad()
        buildInterface()
        configureAssistant()
        configureWeather()
        updateClock()
        clockTimer = Timer.scheduledTimer(timeInterval: 30, target: self,
                                          selector: #selector(updateClock), userInfo: nil, repeats: true)
        UIApplication.shared.isIdleTimerDisabled = true
    }

    deinit {
        clockTimer?.invalidate()
        UIApplication.shared.isIdleTimerDisabled = false
    }

    private func buildInterface() {
        view.backgroundColor = UIColor(red: 0.035, green: 0.047, blue: 0.09, alpha: 1)

        let root = UIStackView()
        root.axis = .vertical
        root.alignment = .fill
        root.distribution = .equalSpacing
        root.spacing = 12
        root.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(root)

        NSLayoutConstraint.activate([
            root.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor, constant: 14),
            root.leadingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.leadingAnchor, constant: 22),
            root.trailingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.trailingAnchor, constant: -22),
            root.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor, constant: -12)
        ])

        let header = UIStackView()
        header.axis = .horizontal
        header.alignment = .center
        header.distribution = .equalSpacing

        let heading = UIStackView()
        heading.axis = .vertical
        heading.spacing = 3
        greetingLabel.text = "ДОМАШНИЙ ЭКРАН"
        greetingLabel.font = UIFont.systemFont(ofSize: 13, weight: .bold)
        greetingLabel.textColor = UIColor(red: 0.48, green: 0.68, blue: 1, alpha: 1)
        dateLabel.font = UIFont.systemFont(ofSize: 16, weight: .medium)
        dateLabel.textColor = UIColor(white: 0.82, alpha: 1)
        heading.addArrangedSubview(greetingLabel)
        heading.addArrangedSubview(dateLabel)

        clockLabel.font = UIFont.monospacedDigitSystemFont(ofSize: 38, weight: .light)
        clockLabel.textColor = .white
        header.addArrangedSubview(heading)
        header.addArrangedSubview(clockLabel)
        root.addArrangedSubview(header)

        let widgets = UIStackView()
        widgets.axis = .horizontal
        widgets.distribution = .fillEqually
        widgets.spacing = 12
        widgets.addArrangedSubview(makeWidget(title: "ПОГОДА", valueLabel: weatherValueLabel,
                                               initialValue: "Определяем погоду…", symbol: "☀"))
        widgets.addArrangedSubview(makeWidget(title: "СЕЙЧАС ИГРАЕТ", valueLabel: musicValueLabel,
                                               initialValue: "Подключим Яндекс Музыку", symbol: "♫"))
        root.addArrangedSubview(widgets)
        widgets.heightAnchor.constraint(equalToConstant: 82).isActive = true

        let assistantArea = UIStackView()
        assistantArea.axis = .vertical
        assistantArea.alignment = .center
        assistantArea.spacing = 8

        statusLabel.text = "Я рядом. Нажми кнопку, чтобы поговорить"
        statusLabel.font = UIFont.systemFont(ofSize: 18, weight: .medium)
        statusLabel.textColor = .white
        statusLabel.textAlignment = .center
        statusLabel.numberOfLines = 2

        orbButton.setTitle("А", for: .normal)
        orbButton.setTitleColor(.white, for: .normal)
        orbButton.titleLabel?.font = UIFont.systemFont(ofSize: 58, weight: .light)
        orbButton.backgroundColor = UIColor(red: 0.25, green: 0.34, blue: 0.88, alpha: 1)
        orbButton.layer.cornerRadius = 66
        orbButton.layer.borderWidth = 2
        orbButton.layer.borderColor = UIColor(red: 0.48, green: 0.72, blue: 1, alpha: 0.8).cgColor
        orbButton.layer.shadowColor = UIColor.cyan.cgColor
        orbButton.layer.shadowOpacity = 0.35
        orbButton.layer.shadowRadius = 22
        orbButton.addTarget(self, action: #selector(microphoneTapped), for: .touchUpInside)
        orbButton.widthAnchor.constraint(equalToConstant: 132).isActive = true
        orbButton.heightAnchor.constraint(equalToConstant: 132).isActive = true

        listeningHintLabel.text = "ГОЛОСОВОЕ УПРАВЛЕНИЕ"
        listeningHintLabel.font = UIFont.systemFont(ofSize: 10, weight: .semibold)
        listeningHintLabel.textColor = UIColor(white: 0.48, alpha: 1)

        assistantArea.addArrangedSubview(statusLabel)
        assistantArea.addArrangedSubview(orbButton)
        assistantArea.addArrangedSubview(listeningHintLabel)
        root.addArrangedSubview(assistantArea)

        transcriptLabel.text = "Ответы и распознанные фразы будут отображаться здесь"
        transcriptLabel.font = UIFont.systemFont(ofSize: 16, weight: .regular)
        transcriptLabel.textColor = UIColor(white: 0.88, alpha: 1)
        transcriptLabel.textAlignment = .center
        transcriptLabel.numberOfLines = 3
        transcriptLabel.backgroundColor = UIColor(white: 1, alpha: 0.055)
        transcriptLabel.layer.cornerRadius = 14
        transcriptLabel.layer.masksToBounds = true
        transcriptLabel.heightAnchor.constraint(greaterThanOrEqualToConstant: 58).isActive = true
        root.addArrangedSubview(transcriptLabel)

        let shortcuts = UIStackView()
        shortcuts.axis = .horizontal
        shortcuts.distribution = .fillEqually
        shortcuts.spacing = 10
        shortcuts.addArrangedSubview(makeShortcut(title: "⌂  Умный дом"))
        shortcuts.addArrangedSubview(makeShortcut(title: "♫  Музыка"))
        shortcuts.addArrangedSubview(makeShortcut(title: "⚙  Настройки"))
        root.addArrangedSubview(shortcuts)
        shortcuts.heightAnchor.constraint(equalToConstant: 42).isActive = true
    }

    private func makeWidget(title: String, valueLabel: UILabel, initialValue: String,
                            symbol: String) -> UIView {
        let card = UIView()
        card.backgroundColor = UIColor(white: 1, alpha: 0.075)
        card.layer.cornerRadius = 14

        let icon = UILabel()
        icon.text = symbol
        icon.font = UIFont.systemFont(ofSize: 25, weight: .light)
        icon.textColor = UIColor(red: 0.55, green: 0.72, blue: 1, alpha: 1)

        let titleLabel = UILabel()
        titleLabel.text = title
        titleLabel.font = UIFont.systemFont(ofSize: 9, weight: .bold)
        titleLabel.textColor = UIColor(white: 0.57, alpha: 1)

        valueLabel.text = initialValue
        valueLabel.font = UIFont.systemFont(ofSize: 13, weight: .medium)
        valueLabel.textColor = .white
        valueLabel.numberOfLines = 2

        let labels = UIStackView(arrangedSubviews: [titleLabel, valueLabel])
        labels.axis = .vertical
        labels.spacing = 4

        let row = UIStackView(arrangedSubviews: [icon, labels])
        row.axis = .horizontal
        row.alignment = .center
        row.spacing = 12
        row.translatesAutoresizingMaskIntoConstraints = false
        card.addSubview(row)
        NSLayoutConstraint.activate([
            row.leadingAnchor.constraint(equalTo: card.leadingAnchor, constant: 12),
            row.trailingAnchor.constraint(equalTo: card.trailingAnchor, constant: -8),
            row.centerYAnchor.constraint(equalTo: card.centerYAnchor)
        ])
        return card
    }

    private func makeShortcut(title: String) -> UIView {
        let label = UILabel()
        label.text = title
        label.textAlignment = .center
        label.font = UIFont.systemFont(ofSize: 12, weight: .medium)
        label.textColor = UIColor(white: 0.82, alpha: 1)
        label.backgroundColor = UIColor(white: 1, alpha: 0.06)
        label.layer.cornerRadius = 12
        label.layer.masksToBounds = true
        return label
    }

    @objc private func updateClock() {
        let time = DateFormatter()
        time.locale = Locale(identifier: "ru_RU")
        time.dateFormat = "HH:mm"
        clockLabel.text = time.string(from: Date())

        let date = DateFormatter()
        date.locale = Locale(identifier: "ru_RU")
        date.dateFormat = "EEEE, d MMMM"
        dateLabel.text = date.string(from: Date()).capitalized
    }

    private func configureAssistant() {
        assistant.onStateChange = { [weak self] state in
            DispatchQueue.main.async {
                self?.statusLabel.text = state
            }
        }
        assistant.onRecognizedText = { [weak self] text in
            DispatchQueue.main.async {
                self?.transcriptLabel.text = "Ты: " + text
            }
        }
        assistant.onFinalText = { [weak self] text in
            DispatchQueue.main.async {
                self?.handleRecognizedCommand(text)
            }
        }
        assistant.requestPermissions { [weak self] allowed in
            self?.statusLabel.text = allowed
                ? "Я рядом. Нажми кнопку, чтобы поговорить"
                : "Разреши доступ к микрофону и распознаванию речи"
        }
    }

    private func configureWeather() {
        weatherService.onUpdate = { [weak self] value in
            self?.currentWeatherText = value
            self?.weatherValueLabel.text = value
        }
        weatherService.start()
    }


    private func handleRecognizedCommand(_ phrase: String) {
        var command = phrase.lowercased()
            .trimmingCharacters(in: .whitespacesAndNewlines)
        if command.hasPrefix("алиса") {
            command = String(command.dropFirst("алиса".count))
                .trimmingCharacters(in: .whitespacesAndNewlines)
        }

        let answer: String
        if command.contains("погод") || command.contains("на улице") {
            answer = "Сейчас у вас: \(currentWeatherText)."
        } else if command.contains("время") || command.contains("который час") {
            let formatter = DateFormatter()
            formatter.locale = Locale(identifier: "ru_RU")
            formatter.dateFormat = "HH:mm"
            answer = "Сейчас \(formatter.string(from: Date()))."
        } else if command.contains("дата") || command.contains("число") || command.contains("какой сегодня день") {
            let formatter = DateFormatter()
            formatter.locale = Locale(identifier: "ru_RU")
            formatter.dateFormat = "d MMMM, EEEE"
            answer = "Сегодня \(formatter.string(from: Date()))."
        } else if command.contains("привет") || command.contains("здравствуй") {
            answer = "Привет! Я здесь. Чем помочь?"
        } else if command.contains("что ты умеешь") || command.contains("помощь") {
            answer = "Пока я умею сообщать время, дату и погоду. Остальные функции мы постепенно подключим."
        } else if command.isEmpty {
            answer = "Я слушаю. Скажи, что тебе нужно."
        } else {
            answer = "Я услышала: \(phrase). Пока я умею отвечать на вопросы о времени, дате и погоде."
        }

        transcriptLabel.text = "Ты: \(phrase)\n\nАлиса: \(answer)"
        statusLabel.text = "Готова помочь"
        assistantIsListening = false
        orbButton.backgroundColor = UIColor(red: 0.25, green: 0.34, blue: 0.88, alpha: 1)
        assistant.speak(answer)
    }

    @objc private func microphoneTapped() {
        if assistantIsListening {
            assistant.stopListening()
            statusLabel.text = "Готова слушать"
            orbButton.backgroundColor = UIColor(red: 0.25, green: 0.34, blue: 0.88, alpha: 1)
        } else {
            assistant.startListening()
            orbButton.backgroundColor = UIColor(red: 0.08, green: 0.58, blue: 0.78, alpha: 1)
        }
        assistantIsListening.toggle()
    }
}
