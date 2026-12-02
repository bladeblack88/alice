import Foundation
import Speech
import AVFoundation

final class VoiceAssistant {
    var onStateChange: ((String) -> Void)?
    var onRecognizedText: ((String) -> Void)?
    var onFinalText: ((String) -> Void)?

    private let audioEngine = AVAudioEngine()
    private let synthesizer = AVSpeechSynthesizer()
    private let recognizer = SFSpeechRecognizer(locale: Locale(identifier: "ru-RU"))
    private var recognitionRequest: SFSpeechAudioBufferRecognitionRequest?
    private var recognitionTask: SFSpeechRecognitionTask?

    func requestPermissions(completion: @escaping (Bool) -> Void) {
        SFSpeechRecognizer.requestAuthorization { status in
            AVAudioSession.sharedInstance().requestRecordPermission { micAllowed in
                DispatchQueue.main.async {
                    completion(status == .authorized && micAllowed)
                }
            }
        }
    }

    func startListening() {
        guard !audioEngine.isRunning else { return }
        guard let recognizer = recognizer, recognizer.isAvailable else {
            onStateChange?("Распознавание речи сейчас недоступно")
            return
        }

        do {
            try AVAudioSession.sharedInstance().setCategory(.record, mode: .measurement, options: .duckOthers)
            try AVAudioSession.sharedInstance().setActive(true, options: .notifyOthersOnDeactivation)
            recognitionTask?.cancel()
            recognitionTask = nil

            let request = SFSpeechAudioBufferRecognitionRequest()
            request.shouldReportPartialResults = true
            recognitionRequest = request

            let inputNode = audioEngine.inputNode
            inputNode.removeTap(onBus: 0)
            inputNode.installTap(onBus: 0, bufferSize: 1024, format: inputNode.outputFormat(forBus: 0)) { buffer, _ in
                request.append(buffer)
            }

            audioEngine.prepare()
            try audioEngine.start()
            onStateChange?("Слушаю…")

            recognitionTask = recognizer.recognitionTask(with: request) { [weak self] result, error in
                if let result = result {
                    let text = result.bestTranscription.formattedString
                    DispatchQueue.main.async {
                        self?.onRecognizedText?(text)
                        if result.isFinal {
                            self?.onFinalText?(text)
                            self?.stopListening()
                        }
                    }
                }
                if error != nil {
                    DispatchQueue.main.async {
                        self?.stopListening()
                        self?.onStateChange?("Не удалось распознать речь. Попробуйте ещё раз.")
                    }
                }
            }
        } catch {
            onStateChange?("Не удалось включить микрофон")
        }
    }

    func stopListening() {
        if audioEngine.isRunning {
            audioEngine.stop()
            audioEngine.inputNode.removeTap(onBus: 0)
        }
        recognitionRequest?.endAudio()
        recognitionRequest = nil
    }

    func speak(_ text: String) {
        do {
            try AVAudioSession.sharedInstance().setCategory(.playback, mode: .spokenAudio, options: [.duckOthers])
            try AVAudioSession.sharedInstance().setActive(true)
        } catch {
            // Speech synthesis can still be attempted with the current audio session.
        }
        let utterance = AVSpeechUtterance(string: text)
        utterance.voice = AVSpeechSynthesisVoice(language: "ru-RU")
        utterance.rate = AVSpeechUtteranceDefaultSpeechRate
        synthesizer.speak(utterance)
    }
}
