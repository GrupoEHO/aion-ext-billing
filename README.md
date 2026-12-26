# aion-ext-billing

External AION `#EXT` module `aion/billing` (ABI v1) for native Google Play Billing (Android) and StoreKit 2 (iOS) subscriptions via RevenueCat, with a safe Web stub.

## Install
```bash
aion ext install github.com/GrupoEHO/aion-ext-billing@v1.0.0
```

## Configuration (`aion.toml`)
```toml
[client_env]
REVENUECAT_ANDROID_API_KEY = "goog_..."
REVENUECAT_IOS_API_KEY = "appl_..."

[extensions]
"aion/billing" = "1.0.0"
```

## Exposed Functions (`#EXT:billing = "aion/billing@1.0"`)
- `billing.configure(app_user_id: str) -> map<str, any>`
- `billing.get_offerings() -> list<any>`
- `billing.purchase(package_id: str) -> map<str, any>`
- `billing.restore() -> map<str, any>`

## Local Editable Dev
```bash
aion ext checkout ./aion-ext-billing
aion ext build aion/billing
```
