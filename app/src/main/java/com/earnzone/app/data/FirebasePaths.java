package com.earnzone.app.data;

/**
 * Centralized Firestore paths and Cloud Function names strictly matching the EarnZone data contract.
 * Note: Client code NEVER writes coins, balance, level, or streak directly.
 */
public final class FirebasePaths {

    private FirebasePaths() {}

    // Top-level collections
    public static final String COL_USERS = "users";
    public static final String COL_SETTINGS = "settings";
    public static final String COL_STREAK_CONFIG = "streakConfig";
    public static final String COL_LEVELS = "levels";
    public static final String COL_ACHIEVEMENTS = "achievements";
    public static final String COL_BANNERS = "banners";
    public static final String COL_SPIN_CONFIG = "spinConfig";
    public static final String COL_SCRATCH_CONFIG = "scratchConfig";
    public static final String COL_VIDEO_CONFIG = "videoConfig";
    public static final String COL_TASKS = "tasks";
    public static final String COL_TASK_SUBMISSIONS = "taskSubmissions";
    public static final String COL_TOURNAMENTS = "tournaments";
    public static final String COL_TOURNAMENT_PARTICIPANTS = "tournamentParticipants";
    public static final String COL_LUCKY_DRAWS = "luckyDraws";
    public static final String COL_LUCKY_DRAW_TICKETS = "luckyDrawTickets";
    public static final String COL_TRANSACTIONS = "transactions";
    public static final String COL_WITHDRAWALS = "withdrawals";
    public static final String COL_REFERRALS = "referrals";
    public static final String COL_SUPPORT_TICKETS = "supportTickets";
    public static final String COL_FAQS = "faqs";

    // Subcollections
    public static final String SUB_DEVICES = "devices";
    public static final String SUB_NOTIFICATIONS = "notifications";
    public static final String SUB_SETTINGS = "settings";
    public static final String SUB_ACHIEVEMENTS = "achievements";
    public static final String SUB_MESSAGES = "messages";

    // Singleton document IDs
    public static final String DOC_APP = "app";
    public static final String DOC_FEATURES = "features";
    public static final String DOC_UNITY = "unity";
    public static final String DOC_MAIN = "main";
    public static final String DOC_NOTIFICATIONS = "notifications";

    // Callable Cloud Functions
    public static final String FN_REGISTER_USER = "registerUser";
    public static final String FN_CLAIM_DAILY_BONUS = "claimDailyBonus";
    public static final String FN_SPIN_WHEEL = "spinWheel";
    public static final String FN_SCRATCH_CARD = "scratchCard";
    public static final String FN_CLAIM_VIDEO_REWARD = "claimVideoReward";
    public static final String FN_CLAIM_DOUBLE_REWARD = "claimDoubleReward";
    public static final String FN_SUBMIT_TASK = "submitTask";
    public static final String FN_JOIN_TOURNAMENT = "joinTournament";
    public static final String FN_BUY_LUCKY_DRAW_TICKET = "buyLuckyDrawTicket";
    public static final String FN_REQUEST_WITHDRAWAL = "requestWithdrawal";
    public static final String FN_CREATE_SUPPORT_TICKET = "createSupportTicket";
    public static final String FN_ADD_TICKET_MESSAGE = "addTicketMessage";
    public static final String FN_DELETE_MY_ACCOUNT = "deleteMyAccount";

    // FCM Topics
    public static final String TOPIC_ALL = "all";

    // Storage folders
    public static final String STORAGE_TASK_PROOFS = "task_proofs";
    public static final String STORAGE_SUPPORT_ATTACHMENTS = "support_attachments";
}
