package com.vehiclemanager.app.ui

import com.vehiclemanager.domain.model.DocType
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.LogCategory
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleStatus

/** Test tags. The root sets testTagsAsResourceId, so adb/uiautomator sees these as resource-ids. */
object TestTags {
    // Common
    const val BACK = "back"
    const val CONFIRM_OK = "confirm_ok"
    const val CONFIRM_CANCEL = "confirm_cancel"
    const val DATE_OK = "date_ok"
    const val PENDING_SYNC = "pending_sync"
    const val OFFLINE_BANNER = "offline_banner"

    // Sign in
    const val SIGNIN_GOOGLE = "signin_google"
    const val SIGNIN_TEST_A = "signin_test_a"
    const val SIGNIN_TEST_B = "signin_test_b"
    const val SIGNIN_ERROR = "signin_error"

    // Garage
    const val GARAGE_LIST = "garage_list"
    const val GARAGE_FAB = "garage_fab"
    const val GARAGE_ADD_VEHICLE = "garage_add_vehicle"
    const val GARAGE_JOIN = "garage_join"
    const val GARAGE_EMPTY = "garage_empty"
    const val GARAGE_EMPTY_ADD = "garage_empty_add"
    const val GARAGE_EMPTY_JOIN = "garage_empty_join"
    const val GARAGE_FILTER_ACTIVE = "garage_filter_active"
    const val GARAGE_FILTER_ARCHIVED = "garage_filter_archived"
    const val GARAGE_ATTENTION = "garage_attention"
    const val GARAGE_SPEND = "garage_spend"
    const val GARAGE_SETTINGS = "garage_settings"
    fun vehicleCard(reg: String) = "vehicle_card_$reg"

    // Vehicle form
    const val VF_NAME = "vf_name"
    const val VF_REG = "vf_reg"
    const val VF_ODOMETER = "vf_odometer"
    const val VF_SAVE = "vf_save"
    fun vfCategory(c: VehicleCategory) = "vf_category_${c.name.lowercase()}"
    fun vfFuel(f: FuelType) = "vf_fuel_${f.name.lowercase()}"
    fun vfStatus(s: VehicleStatus) = "vf_status_${s.name.lowercase()}"

    // Vehicle detail
    const val VD_TITLE = "vd_title"
    const val VD_EDIT = "vd_edit"
    const val VD_MENU = "vd_menu"
    const val VD_MENU_STATUS = "vd_menu_status"
    const val VD_MENU_DELETE = "vd_menu_delete"
    const val VD_MENU_LEAVE = "vd_menu_leave"
    const val VD_ODOMETER = "vd_odometer"
    const val VD_ROLE = "vd_role"
    fun vdTab(i: Int) = "vd_tab_$i"
    fun statusOption(s: VehicleStatus) = "status_option_${s.name.lowercase()}"

    // Documents
    fun docCard(t: DocType) = "doc_card_${t.name.lowercase()}"
    fun docAction(t: DocType) = "doc_action_${t.name.lowercase()}"
    fun docHistory(t: DocType) = "doc_history_${t.name.lowercase()}"
    const val CF_REF = "cf_ref"
    const val CF_PROVIDER = "cf_provider"
    const val CF_VALID_FROM = "cf_valid_from"
    const val CF_VALID_UNTIL = "cf_valid_until"
    const val CF_NOTES = "cf_notes"
    const val CF_SAVE = "cf_save"
    const val CF_DELETE = "cf_delete"
    const val CF_PLUS_6M = "cf_plus_6m"
    const val CF_PLUS_1Y = "cf_plus_1y"
    fun cfType(t: DocType) = "cf_type_${t.name.lowercase()}"

    // Logs
    const val LOGS_LIST = "logs_list"
    const val LOGS_FAB = "logs_fab"
    const val LOGS_EMPTY = "logs_empty"
    fun logsFilter(c: LogCategory?) = "logs_filter_${c?.name?.lowercase() ?: "all"}"
    fun logRow(title: String) = "log_row_$title"
    const val LF_TITLE = "lf_title"
    const val LF_DATE = "lf_date"
    const val LF_ODOMETER = "lf_odometer"
    const val LF_AMOUNT = "lf_amount"
    const val LF_VENDOR = "lf_vendor"
    const val LF_NOTES = "lf_notes"
    const val LF_SAVE = "lf_save"
    const val LF_DELETE = "lf_delete"
    fun lfCategory(c: LogCategory) = "lf_category_${c.name.lowercase()}"

    // Members and join
    const val MEMBERS_INVITE_CODE = "members_invite_code"
    const val MEMBERS_COPY = "members_copy"
    const val MEMBERS_SHARE = "members_share"
    const val MEMBERS_REGENERATE = "members_regenerate"
    const val MEMBERS_MAKE_OWNER = "members_make_owner"
    const val MEMBERS_MAKE_CONTRIBUTOR = "members_make_contributor"
    const val MEMBERS_MAKE_VIEWER = "members_make_viewer"
    const val MEMBERS_REMOVE = "members_remove"
    const val MEMBERS_LEAVE = "members_leave"
    fun memberRow(name: String) = "member_row_$name"
    fun memberMenu(name: String) = "member_menu_$name"
    const val JOIN_CODE = "join_code"
    const val JOIN_SUBMIT = "join_submit"
    const val JOIN_ERROR = "join_error"

    // Spend
    const val SPEND_YEAR = "spend_year"
    const val SPEND_YEAR_PREV = "spend_year_prev"
    const val SPEND_YEAR_NEXT = "spend_year_next"
    const val SPEND_TOTAL = "spend_total"
    const val SPEND_BY_CATEGORY = "spend_by_category"
    const val SPEND_BY_MONTH = "spend_by_month"
    const val GS_TOTAL = "gs_total"
    const val GS_BY_VEHICLE = "gs_by_vehicle"

    // Settings
    const val SETTINGS_ACCOUNT = "settings_account"
    const val SETTINGS_SIGN_OUT = "settings_sign_out"
    const val SETTINGS_REMINDERS = "settings_reminders"
    const val SETTINGS_RUN_REMINDERS = "settings_run_reminders"
    const val SETTINGS_NOTIF_BLOCKED = "settings_notif_blocked"
    const val SETTINGS_SAMPLE_DATA = "settings_sample_data"
}
