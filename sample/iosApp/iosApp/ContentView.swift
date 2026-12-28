/*
 * Copyright (C) 2026 compose-jindong
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import SwiftUI
import Shared

struct ContentView: View {
    /// Where the first wave of the app is, in points. Known after its first layout.
    @State private var wave: CGRect?

    var body: some View {
        ZStack {
            ComposeView { rect in
                if wave == nil { wave = rect }
            }
            LaunchCover(wave: wave)
        }
        .ignoresSafeArea(.all)
    }
}

/// Looks like the launch screen, and moves its wave onto the wave of the app while the ground fades.
/// The app already runs behind it, so nothing waits for this.
private struct LaunchCover: View {
    let wave: CGRect?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var hasArrived = false
    @State private var isDone = false

    var body: some View {
        if !isDone {
            GeometryReader { screen in
                let start = CGRect(
                    x: screen.size.width / 2 - 80, y: screen.size.height / 2 - 48, width: 160, height: 96
                )
                let place = hasArrived ? wave ?? start : start
                Color("LaunchGround").opacity(hasArrived ? 0 : 1)
                Image("LaunchWave")
                    .resizable()
                    .frame(width: place.width, height: place.height)
                    .position(x: place.midX, y: place.midY)
            }
            .transition(.opacity)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
            .onChange(of: wave) { _ in leave() }
            .task {
                // The app can also open without its first wave.
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                leave()
            }
        }
    }

    private func leave() {
        guard !hasArrived else { return }
        if reduceMotion {
            isDone = true
            return
        }
        withAnimation(.timingCurve(0.3, 0, 0.1, 1, duration: 0.32)) { hasArrived = true }
        // A view that is already on its way out no longer moves, so it leaves only after it has arrived.
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.32) {
            withAnimation(.linear(duration: 0.1)) { isDone = true }
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    let onFirstWave: (CGRect) -> Void

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController { x, y, width, height in
            let rect = CGRect(x: x.doubleValue, y: y.doubleValue, width: width.doubleValue, height: height.doubleValue)
            // Compose reports this during its layout, when SwiftUI state must not change.
            DispatchQueue.main.async { onFirstWave(rect) }
        }
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
    }
}
