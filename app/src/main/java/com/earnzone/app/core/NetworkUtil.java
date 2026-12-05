package com.earnzone.app.core;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import com.earnzone.app.R;
import com.google.firebase.functions.FirebaseFunctionsException;

/**
 * Connectivity helper and user-friendly error translator for Firestore and Cloud Functions.
 */
public final class NetworkUtil {

    private NetworkUtil() {}

    public static boolean isOnline(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        Network network = cm.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
    }

    public static String friendlyError(Context context, Exception e) {
        if (!isOnline(context)) {
            return context.getString(R.string.error_offline);
        }
        if (e instanceof FirebaseFunctionsException) {
            FirebaseFunctionsException ffe = (FirebaseFunctionsException) e;
            String msg = ffe.getMessage();
            if (msg != null && !msg.trim().isEmpty() && !msg.equalsIgnoreCase("INTERNAL")) {
                return msg;
            }
            if (ffe.getCode() == FirebaseFunctionsException.Code.UNAVAILABLE
                    || ffe.getCode() == FirebaseFunctionsException.Code.DEADLINE_EXCEEDED) {
                return context.getString(R.string.error_network_timeout);
            }
            if (ffe.getCode() == FirebaseFunctionsException.Code.PERMISSION_DENIED) {
                return context.getString(R.string.error_permission_denied);
            }
        }
        if (e != null && e.getMessage() != null && !e.getMessage().trim().isEmpty()) {
            return e.getMessage();
        }
        return context.getString(R.string.error_generic);
    }
}
