// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "Morrow",
    platforms: [.iOS(.v17)],
    products: [.library(name: "Morrow", targets: ["Morrow"])],
    targets: [.target(name: "Morrow")]
)
