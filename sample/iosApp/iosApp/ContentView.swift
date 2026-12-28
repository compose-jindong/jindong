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
    /// The first frame of the app has only the launch picture, so that iOS fades from it to the same picture.
    @State private var showsApp = false

    var body: some View {
        ZStack {
            Color("LaunchGround")
            Image("LaunchLogo")
            if showsApp {
                ComposeView()
            }
        }
        .ignoresSafeArea(.all)
        .task { showsApp = true }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let controller = MainViewControllerKt.MainViewController()
        // The color of the launch screen, until the first frame.
        controller.view.backgroundColor = UIColor(named: "LaunchGround")
        return controller
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
    }
}
