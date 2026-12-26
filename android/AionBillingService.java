package dev.aion.ext.billing;

import android.app.Activity;
import android.content.Context;

import com.revenuecat.purchases.CustomerInfo;
import com.revenuecat.purchases.EntitlementInfo;
import com.revenuecat.purchases.Offerings;
import com.revenuecat.purchases.Package;
import com.revenuecat.purchases.PurchaseParams;
import com.revenuecat.purchases.Purchases;
import com.revenuecat.purchases.PurchasesConfiguration;
import com.revenuecat.purchases.PurchasesError;
import com.revenuecat.purchases.interfaces.LogInCallback;
import com.revenuecat.purchases.interfaces.PurchaseCallback;
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback;
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback;
import com.revenuecat.purchases.models.StoreTransaction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Native Android bridge for aion/billing@1.0.0 backed by RevenueCat + Google Play Billing.
 * Configure `REVENUECAT_ANDROID_API_KEY` in `aion.toml [client_env]`.
 */
public class AionBillingService {
    private static final String ENTITLEMENT_ID = "hogar_pro";
    private static boolean configured = false;
    private static Context appContext;
    private static Activity currentActivity;
    private static String androidApiKey = "";

    public static void init(Context context, Activity activity, String apiKey) {
        appContext = context.getApplicationContext();
        currentActivity = activity;
        androidApiKey = apiKey != null ? apiKey.trim() : "";
    }

    public static Map<String, Object> configure(String appUserId) throws Exception {
        if (appContext == null || androidApiKey.isEmpty()) {
            throw new IllegalStateException("not_configured");
        }
        CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
        if (!configured) {
            PurchasesConfiguration config = new PurchasesConfiguration.Builder(appContext, androidApiKey)
                    .appUserID(appUserId)
                    .build();
            Purchases.configure(config);
            configured = true;
            Map<String, Object> out = new HashMap<>();
            out.put("configured", true);
            out.put("platform", "android");
            out.put("app_user_id", appUserId);
            return out;
        }
        Purchases.getSharedInstance().logIn(appUserId, new LogInCallback() {
            @Override
            public void onReceived(CustomerInfo customerInfo, boolean created) {
                Map<String, Object> out = new HashMap<>();
                out.put("configured", true);
                out.put("platform", "android");
                out.put("app_user_id", appUserId);
                out.put("active", isEntitled(customerInfo));
                future.complete(out);
            }

            @Override
            public void onError(PurchasesError error) {
                future.completeExceptionally(new RuntimeException("network_error:" + error.getMessage()));
            }
        });
        return future.get();
    }

    public static List<Map<String, Object>> get_offerings() throws Exception {
        if (!configured) {
            throw new IllegalStateException("not_configured");
        }
        CompletableFuture<List<Map<String, Object>>> future = new CompletableFuture<>();
        Purchases.getSharedInstance().getOfferings(new ReceiveOfferingsCallback() {
            @Override
            public void onReceived(Offerings offerings) {
                List<Map<String, Object>> list = new ArrayList<>();
                if (offerings.getCurrent() != null) {
                    for (Package pkg : offerings.getCurrent().getAvailablePackages()) {
                        Map<String, Object> item = new HashMap<>();
                        item.put("id", pkg.getIdentifier());
                        item.put("product_id", pkg.getProduct().getId());
                        item.put("title", pkg.getProduct().getTitle());
                        item.put("price", pkg.getProduct().getPrice().getFormatted());
                        list.add(item);
                    }
                }
                future.complete(list);
            }

            @Override
            public void onError(PurchasesError error) {
                future.completeExceptionally(new RuntimeException("network_error:" + error.getMessage()));
            }
        });
        return future.get();
    }

    public static Map<String, Object> purchase(String packageId) throws Exception {
        if (!configured || currentActivity == null) {
            throw new IllegalStateException("not_configured");
        }
        CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
        Purchases.getSharedInstance().getOfferings(new ReceiveOfferingsCallback() {
            @Override
            public void onReceived(Offerings offerings) {
                Package target = null;
                if (offerings.getCurrent() != null) {
                    for (Package pkg : offerings.getCurrent().getAvailablePackages()) {
                        if (pkg.getIdentifier().equals(packageId) || pkg.getProduct().getId().equals(packageId)) {
                            target = pkg;
                            break;
                        }
                    }
                }
                if (target == null) {
                    future.completeExceptionally(new RuntimeException("purchase_failed:package_not_found"));
                    return;
                }
                Purchases.getSharedInstance().purchase(
                        new PurchaseParams.Builder(currentActivity, target).build(),
                        new PurchaseCallback() {
                            @Override
                            public void onCompleted(StoreTransaction storeTransaction, CustomerInfo customerInfo) {
                                future.complete(toResultMap(customerInfo, storeTransaction != null ? storeTransaction.getOrderId() : ""));
                            }

                            @Override
                            public void onError(PurchasesError error, boolean userCancelled) {
                                String code = userCancelled ? "user_cancelled" : "purchase_failed";
                                future.completeExceptionally(new RuntimeException(code + ":" + error.getMessage()));
                            }
                        }
                );
            }

            @Override
            public void onError(PurchasesError error) {
                future.completeExceptionally(new RuntimeException("network_error:" + error.getMessage()));
            }
        });
        return future.get();
    }

    public static Map<String, Object> restore() throws Exception {
        if (!configured) {
            throw new IllegalStateException("not_configured");
        }
        CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
        Purchases.getSharedInstance().restorePurchases(new ReceiveCustomerInfoCallback() {
            @Override
            public void onReceived(CustomerInfo customerInfo) {
                future.complete(toResultMap(customerInfo, ""));
            }

            @Override
            public void onError(PurchasesError error) {
                future.completeExceptionally(new RuntimeException("network_error:" + error.getMessage()));
            }
        });
        return future.get();
    }

    private static boolean isEntitled(CustomerInfo info) {
        if (info == null) return false;
        EntitlementInfo ent = info.getEntitlements().get(ENTITLEMENT_ID);
        return ent != null && ent.isActive();
    }

    private static Map<String, Object> toResultMap(CustomerInfo info, String txId) {
        Map<String, Object> out = new HashMap<>();
        boolean active = isEntitled(info);
        out.put("active", active);
        out.put("status", active ? "active" : "expired");
        out.put("transaction_id", txId != null ? txId : "");
        return out;
    }
}
