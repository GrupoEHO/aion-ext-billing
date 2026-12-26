import Foundation
import RevenueCat

/// Native iOS bridge for aion/billing@1.0.0 backed by RevenueCat + StoreKit 2.
/// Configure `REVENUECAT_IOS_API_KEY` in `aion.toml [client_env]`.
public final class AionBillingService {
    private static let entitlementId = "hogar_pro"
    private static var configured = false
    private static var iosApiKey = ""

    public static func initKey(_ apiKey: String) {
        iosApiKey = apiKey.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    public static func configure(app_user_id: String) async throws -> [String: Any] {
        guard !iosApiKey.isEmpty else {
            throw NSError(domain: "aion.billing", code: 1, userInfo: [NSLocalizedDescriptionKey: "not_configured"])
        }
        if !configured {
            Purchases.configure(withAPIKey: iosApiKey, appUserID: app_user_id)
            configured = true
            return [
                "configured": true,
                "platform": "ios",
                "app_user_id": app_user_id,
            ]
        }
        let (customerInfo, _) = try await Purchases.shared.logIn(app_user_id)
        return [
            "configured": true,
            "platform": "ios",
            "app_user_id": app_user_id,
            "active": isEntitled(customerInfo),
        ]
    }

    public static func get_offerings() async throws -> [[String: Any]] {
        guard configured else {
            throw NSError(domain: "aion.billing", code: 1, userInfo: [NSLocalizedDescriptionKey: "not_configured"])
        }
        let offerings = try await Purchases.shared.offerings()
        guard let current = offerings.current else { return [] }
        return current.availablePackages.map { pkg in
            [
                "id": pkg.identifier,
                "product_id": pkg.storeProduct.productIdentifier,
                "title": pkg.storeProduct.localizedTitle,
                "price": pkg.storeProduct.localizedPriceString,
            ]
        }
    }

    public static func purchase(package_id: String) async throws -> [String: Any] {
        guard configured else {
            throw NSError(domain: "aion.billing", code: 1, userInfo: [NSLocalizedDescriptionKey: "not_configured"])
        }
        let offerings = try await Purchases.shared.offerings()
        guard let target = offerings.current?.availablePackages.first(where: {
            $0.identifier == package_id || $0.storeProduct.productIdentifier == package_id
        }) else {
            throw NSError(domain: "aion.billing", code: 2, userInfo: [NSLocalizedDescriptionKey: "purchase_failed"])
        }
        let result = try await Purchases.shared.purchase(package: target)
        if result.userCancelled {
            throw NSError(domain: "aion.billing", code: 3, userInfo: [NSLocalizedDescriptionKey: "user_cancelled"])
        }
        let active = isEntitled(result.customerInfo)
        return [
            "active": active,
            "status": active ? "active" : "expired",
            "transaction_id": result.transaction?.transactionIdentifier ?? "",
        ]
    }

    public static func restore() async throws -> [String: Any] {
        guard configured else {
            throw NSError(domain: "aion.billing", code: 1, userInfo: [NSLocalizedDescriptionKey: "not_configured"])
        }
        let info = try await Purchases.shared.restorePurchases()
        let active = isEntitled(info)
        return [
            "active": active,
            "status": active ? "active" : "expired",
            "transaction_id": "",
        ]
    }

    private static func isEntitled(_ info: CustomerInfo) -> Bool {
        return info.entitlements[entitlementId]?.isActive == true
    }
}
