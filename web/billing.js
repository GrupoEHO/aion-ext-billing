// Web stub for aion/billing@1.0.0
// Subscriptions are purchased/restored natively on Android (Play Store) or iOS (App Store).

export async function configure(appUserId) {
  return {
    configured: false,
    platform: "web",
    app_user_id: String(appUserId || ""),
  };
}

export async function get_offerings() {
  return [];
}

export async function purchase(_packageId) {
  const err = new Error("Las suscripciones se activan desde la app móvil (Google Play o App Store).");
  err.code = "unsupported_platform";
  throw err;
}

export async function restore() {
  const err = new Error("Restaurar compras está disponible en la app móvil (Android / iOS).");
  err.code = "unsupported_platform";
  throw err;
}
