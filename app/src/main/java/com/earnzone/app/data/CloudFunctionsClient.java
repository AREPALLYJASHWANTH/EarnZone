package com.earnzone.app.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.HttpsCallableResult;

import java.util.HashMap;
import java.util.Map;

/**
 * Typed Java client for all 13 EarnZone Callable Cloud Functions.
 * All rewards, withdrawals, ticket creations, and account operations are executed server-side.
 */
public class CloudFunctionsClient {

    public interface Callback {
        void onSuccess(@NonNull Map<String, Object> data);
        void onError(@NonNull Exception e);
    }

    private final FirebaseFunctions functions;

    public CloudFunctionsClient() {
        this.functions = FirebaseFunctions.getInstance();
    }

    @SuppressWarnings("unchecked")
    private void call(@NonNull String functionName, @Nullable Map<String, Object> payload, @NonNull Callback callback) {
        functions.getHttpsCallable(functionName)
                .call(payload != null ? payload : new HashMap<>())
                .addOnSuccessListener((HttpsCallableResult result) -> {
                    Object raw = result.getData();
                    if (raw instanceof Map) {
                        callback.onSuccess((Map<String, Object>) raw);
                    } else {
                        Map<String, Object> wrapped = new HashMap<>();
                        if (raw != null) wrapped.put("result", raw);
                        callback.onSuccess(wrapped);
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    public void registerUser(String name, String email, String photoUrl, String deviceId,
                             @Nullable String referralCode, String language, Callback cb) {
        Map<String, Object> data = new HashMap<>();
        data.put("name", name != null ? name : "");
        data.put("email", email != null ? email : "");
        data.put("photoUrl", photoUrl != null ? photoUrl : "");
        data.put("deviceId", deviceId);
        data.put("language", language != null ? language : "en");
        data.put("acceptedTerms", true);
        data.put("confirmedAdult", true);
        if (referralCode != null && !referralCode.trim().isEmpty()) {
            data.put("referralCode", referralCode.trim().toUpperCase());
        }
        call(FirebasePaths.FN_REGISTER_USER, data, cb);
    }

    public void claimDailyBonus(Callback cb) {
        call(FirebasePaths.FN_CLAIM_DAILY_BONUS, null, cb);
    }

    public void spinWheel(Callback cb) {
        call(FirebasePaths.FN_SPIN_WHEEL, null, cb);
    }

    public void scratchCard(Callback cb) {
        call(FirebasePaths.FN_SCRATCH_CARD, null, cb);
    }

    public void claimVideoReward(Callback cb) {
        call(FirebasePaths.FN_CLAIM_VIDEO_REWARD, null, cb);
    }

    public void claimDoubleReward(@NonNull String source, @Nullable String referenceId, long originalCoins, Callback cb) {
        Map<String, Object> data = new HashMap<>();
        data.put("source", source);
        if (referenceId != null) data.put("referenceId", referenceId);
        data.put("originalCoins", originalCoins);
        call(FirebasePaths.FN_CLAIM_DOUBLE_REWARD, data, cb);
    }

    public void submitTask(@NonNull String taskId, @NonNull String proofUrl, @Nullable String note, Callback cb) {
        Map<String, Object> data = new HashMap<>();
        data.put("taskId", taskId);
        data.put("proofUrl", proofUrl);
        if (note != null && !note.trim().isEmpty()) {
            data.put("note", note.trim());
        }
        call(FirebasePaths.FN_SUBMIT_TASK, data, cb);
    }

    public void joinTournament(@NonNull String tournamentId, Callback cb) {
        Map<String, Object> data = new HashMap<>();
        data.put("tournamentId", tournamentId);
        call(FirebasePaths.FN_JOIN_TOURNAMENT, data, cb);
    }

    public void buyLuckyDrawTicket(@NonNull String drawId, int quantity, Callback cb) {
        Map<String, Object> data = new HashMap<>();
        data.put("drawId", drawId);
        data.put("quantity", quantity);
        call(FirebasePaths.FN_BUY_LUCKY_DRAW_TICKET, data, cb);
    }

    public void requestWithdrawal(@NonNull String method, @NonNull String accountDetails, long coins, Callback cb) {
        Map<String, Object> data = new HashMap<>();
        data.put("method", method);
        data.put("account", accountDetails);
        data.put("accountDetails", accountDetails);
        data.put("amount", coins);
        data.put("coins", coins);
        call(FirebasePaths.FN_REQUEST_WITHDRAWAL, data, cb);
    }

    public void createSupportTicket(@NonNull String subject, @NonNull String message, @Nullable String attachmentUrl, Callback cb) {
        Map<String, Object> data = new HashMap<>();
        data.put("subject", subject);
        data.put("message", message);
        if (attachmentUrl != null && !attachmentUrl.isEmpty()) {
            data.put("imageUrl", attachmentUrl);
            data.put("attachmentUrl", attachmentUrl);
        }
        call(FirebasePaths.FN_CREATE_SUPPORT_TICKET, data, cb);
    }

    public void addTicketMessage(@NonNull String ticketId, @NonNull String message, @Nullable String attachmentUrl, Callback cb) {
        Map<String, Object> data = new HashMap<>();
        data.put("ticketId", ticketId);
        data.put("message", message);
        if (attachmentUrl != null && !attachmentUrl.isEmpty()) {
            data.put("imageUrl", attachmentUrl);
        }
        call(FirebasePaths.FN_ADD_TICKET_MESSAGE, data, cb);
    }

    public void deleteMyAccount(Callback cb) {
        call(FirebasePaths.FN_DELETE_MY_ACCOUNT, null, cb);
    }

    public static long extractLong(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v instanceof Number) return ((Number) v).longValue();
            if (v instanceof String) {
                try {
                    return Long.parseLong((String) v);
                } catch (NumberFormatException ignored) {}
            }
        }
        return 0L;
    }

    public static int extractInt(Map<String, Object> map, int fallback, String... keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v instanceof Number) return ((Number) v).intValue();
        }
        return fallback;
    }

    public static String extractString(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v != null) return String.valueOf(v);
        }
        return "";
    }
}
