import UIKit

final class ViewController: UIViewController {
    private let assistant = VoiceAssistant()
    private let titleLabel = UILabel()
    private let statusLabel = UILabel()
    private let transcriptLabel = UILabel()
    private let orbButton = UIButton(type: .custom)
    private let hintLabel = UILabel()

    override func viewDidLoad() {
        super.viewDidLoad()
        buildInterface()
        configureAssistant()
        UIApplication.shared.isIdleTimerDisabled = true
    }

    private func buildInterface() {
        view.backgroundColor = UIColor(red: 0.035, green: 0.045, blue: 0.09, alpha: 1)

        titleLabel.text = "АЛИСА ДОМ"
        titleLabel.font = UIFont.systemFont(ofSize: 15, weight: .semibold)
        titleLabel.textColor = UIColor(white: 0.75, alpha: 1)
        titleLabel.textAlignment = .center
        titleLabel.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(titleLabel)

        statusLabel.text = "Я рядом. Нажми и задай вопрос"
        statusLabel.font = UIFont.systemFont(ofSize: 21, weight: .medium)
        statusLabel.textColor = .white
        statusLabel.textAlignment = .center
        statusLabel.numberOfLines = 0
        statusLabel.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(statusLabel)

        orbButton.setTitle("●", for: .normal)
        orbButton.setTitleColor(.white, for: .normal)
        orbButton.titleLabel?.font = UIFont.systemFont(ofSize: 76, weight: .light)
        orbButton.backgroundColor = UIColor(red: 0.22, green: 0.30, blue: 0.85, alpha: 1)
        orbButton.layer.cornerRadius = 86
        orbButton.layer.shadowColor = UIColor.cyan.cgColor
        orbButton.layer.shadowOpacity = 0.45
        orbButton.layer.shadowRadius = 28
        orbButton.translatesAutoresizingMaskIntoConstraints = false
        orbButton.addTarget(self, action: #selector(microphoneTapped), for: .touchUpInside)
        view.addSubview(orbButton)

        transcriptLabel.text = "Здесь появятся твои вопросы и ответы"
        transcriptLabel.font = UIFont.systemFont(ofSize: 19, weight: .regular)
        transcriptLabel.textColor = UIColor(white: 0.88, alpha: 1)
        transcriptLabel.textAlignment = .center
        transcriptLabel.numberOfLines = 0
        transcriptLabel.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(transcriptLabel)

        hintLabel.text = "Голосовой прототип · версия 0.1"
        hintLabel.font = UIFont.systemFont(ofSize: 12)
        hintLabel.textColor = UIColor(white: 0.48, alpha: 1)
        hintLabel.textAlignment = .center
        hintLabel.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(hintLabel)

        NSLayoutConstraint.activate([
            titleLabel.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor, constant: 26),
            titleLabel.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            statusLabel.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            statusLabel.bottomAnchor.constraint(equalTo: orbButton.topAnchor, constant: -34),
            statusLabel.leadingAnchor.constraint(greaterThanOrEqualTo: view.leadingAnchor, constant: 24),
            statusLabel.trailingAnchor.constraint(lessThanOrEqualTo: view.trailingAnchor, constant: -24),
            orbButton.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            orbButton.centerYAnchor.constraint(equalTo: view.centerYAnchor),
            orbButton.widthAnchor.constraint(equalToConstant: 172),
            orbButton.heightAnchor.constraint(equalToConstant: 172),
            transcriptLabel.topAnchor.constraint(equalTo: orbButton.bottomAnchor, constant: 38),
            transcriptLabel.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 28),
            transcriptLabel.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -28),
            hintLabel.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor, constant: -18),
            hintLabel.centerXAnchor.constraint(equalTo: view.centerXAnchor)
        ])
    }

    private func configureAssistant() {
        assistant.onStateChange = { [weak self] state in
            self?.statusLabel.text = state
        }
        assistant.onRecognizedText = { [weak self] text in
            self?.transcriptLabel.text = "Ты: " + text
        }
        assistant.requestPermissions { [weak self] allowed in
            self?.statusLabel.text = allowed
                ? "Я рядом. Нажми и задай вопрос"
                : "Разреши доступ к микрофону и распознаванию речи в настройках"
        }
    }

    @objc private func microphoneTapped() {
        if assistantIsListening {
            assistant.stopListening()
            statusLabel.text = "Остановлено"
        } else {
            assistant.startListening()
        }
        assistantIsListening.toggle()
    }

    private var assistantIsListening = false
}
