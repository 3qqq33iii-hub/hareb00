package com.example.data.model

import org.json.JSONObject

enum class StaffPermissionKey(
  val jsonKey: String,
  val title: String,
  val description: String,
  val defaultGranted: Boolean = false,
  val adminOnly: Boolean = false,
) {
  VIEW_USERS(
    jsonKey = "view_users",
    title = "عرض قائمة المستخدمين",
    description = "الاطلاع على حسابات المستخدمين المسجلين وتفاصيلهم داخل لوحة التحكم",
    defaultGranted = false,
  ),
  DELETE_ADS(
    jsonKey = "delete_ads",
    title = "حذف أي إعلان",
    description = "حذف إعلانات أي مستخدم من تفاصيل الإعلان أو صفحة المعلن",
  ),
  DELETE_STATUSES(
    jsonKey = "delete_statuses",
    title = "حذف الحالات",
    description = "حذف الحالات المخالفة المنشورة من قبل المستخدمين",
  ),
  MANAGE_RESTRICTIONS(
    jsonKey = "manage_restrictions",
    title = "تقييد ومنع المستخدمين",
    description = "فرض أو رفع التقييد الكامل والمنع من النشر والمراسلة",
  ),
  MANAGE_VERIFIED_BADGE(
    jsonKey = "manage_verified_badge",
    title = "شارة التوثيق الزرقاء",
    description = "منح شارة التوثيق الزرقاء للمستخدمين أو إلغاؤها (للأدمن العام فقط)",
    adminOnly = true,
  ),
  MANAGE_SUPPORT(
    jsonKey = "manage_support",
    title = "بريد الدعم والمساعدة",
    description = "قراءة محادثات دعم المستخدمين والرد عليها أو حذفها",
  ),
  MANAGE_ROLES(
    jsonKey = "manage_roles",
    title = "تعيين رتب الإداريين",
    description = "تعديل صلاحية المستخدم بين عضو عادي ومشرف ومراقب ومساعد",
  ),
  DELETE_USERS(
    jsonKey = "delete_users",
    title = "حذف المستخدمين نهائياً",
    description = "حذف حساب المستخدم وإعلاناته وصلاحياته من النظام",
  ),
  MANAGE_APPEARANCE(
    jsonKey = "manage_appearance",
    title = "تعديل مظهر التطبيق",
    description = "إدارة الشريط المتحرك والترويسة وإطارات الأقسام ومظهر البطاقات",
  );

  companion object {
    val DELEGATABLE_ENTRIES: List<StaffPermissionKey> = entries.filterNot { it.adminOnly }
  }
}

data class StaffRolePermissions(
  val viewUsers: Boolean = false,
  val deleteAds: Boolean = false,
  val deleteStatuses: Boolean = false,
  val manageRestrictions: Boolean = false,
  val manageVerifiedBadge: Boolean = false,
  val manageSupport: Boolean = false,
  val manageRoles: Boolean = false,
  val deleteUsers: Boolean = false,
  val manageAppearance: Boolean = false,
) {
  fun isGranted(key: StaffPermissionKey): Boolean = when (key) {
    StaffPermissionKey.VIEW_USERS -> viewUsers
    StaffPermissionKey.DELETE_ADS -> deleteAds
    StaffPermissionKey.DELETE_STATUSES -> deleteStatuses
    StaffPermissionKey.MANAGE_RESTRICTIONS -> manageRestrictions
    StaffPermissionKey.MANAGE_VERIFIED_BADGE -> manageVerifiedBadge
    StaffPermissionKey.MANAGE_SUPPORT -> manageSupport
    StaffPermissionKey.MANAGE_ROLES -> manageRoles
    StaffPermissionKey.DELETE_USERS -> deleteUsers
    StaffPermissionKey.MANAGE_APPEARANCE -> manageAppearance
  }

  fun withPermission(key: StaffPermissionKey, granted: Boolean): StaffRolePermissions = when (key) {
    StaffPermissionKey.VIEW_USERS -> copy(viewUsers = granted)
    StaffPermissionKey.DELETE_ADS -> copy(deleteAds = granted)
    StaffPermissionKey.DELETE_STATUSES -> copy(deleteStatuses = granted)
    StaffPermissionKey.MANAGE_RESTRICTIONS -> copy(manageRestrictions = granted)
    StaffPermissionKey.MANAGE_VERIFIED_BADGE -> copy(manageVerifiedBadge = false)
    StaffPermissionKey.MANAGE_SUPPORT -> copy(manageSupport = granted)
    StaffPermissionKey.MANAGE_ROLES -> copy(manageRoles = granted)
    StaffPermissionKey.DELETE_USERS -> copy(deleteUsers = granted)
    StaffPermissionKey.MANAGE_APPEARANCE -> copy(manageAppearance = granted)
  }

  fun withAll(granted: Boolean): StaffRolePermissions = StaffRolePermissions(
    viewUsers = granted,
    deleteAds = granted,
    deleteStatuses = granted,
    manageRestrictions = granted,
    manageVerifiedBadge = false,
    manageSupport = granted,
    manageRoles = granted,
    deleteUsers = granted,
    manageAppearance = granted,
  )

  fun grantedCount(): Int = StaffPermissionKey.DELEGATABLE_ENTRIES.count { isGranted(it) }

  fun grantedLabels(): List<String> =
    StaffPermissionKey.DELEGATABLE_ENTRIES.filter { isGranted(it) }.map { it.title }

  fun toJson(): JSONObject = JSONObject().apply {
    StaffPermissionKey.entries.forEach { key ->
      put(key.jsonKey, if (key.adminOnly) false else isGranted(key))
    }
  }

  companion object {
    fun allGranted(): StaffRolePermissions = StaffRolePermissions(
      viewUsers = true,
      deleteAds = true,
      deleteStatuses = true,
      manageRestrictions = true,
      manageVerifiedBadge = true,
      manageSupport = true,
      manageRoles = true,
      deleteUsers = true,
      manageAppearance = true,
    )

    fun fromJson(obj: JSONObject?): StaffRolePermissions {
      if (obj == null) return StaffRolePermissions()
      return StaffRolePermissions(
        viewUsers = obj.optBoolean(StaffPermissionKey.VIEW_USERS.jsonKey, StaffPermissionKey.VIEW_USERS.defaultGranted),
        deleteAds = obj.optBoolean(StaffPermissionKey.DELETE_ADS.jsonKey, false),
        deleteStatuses = obj.optBoolean(StaffPermissionKey.DELETE_STATUSES.jsonKey, false),
        manageRestrictions = obj.optBoolean(StaffPermissionKey.MANAGE_RESTRICTIONS.jsonKey, false),
        manageVerifiedBadge = false,
        manageSupport = obj.optBoolean(StaffPermissionKey.MANAGE_SUPPORT.jsonKey, false),
        manageRoles = obj.optBoolean(StaffPermissionKey.MANAGE_ROLES.jsonKey, false),
        deleteUsers = obj.optBoolean(StaffPermissionKey.DELETE_USERS.jsonKey, false),
        manageAppearance = obj.optBoolean(StaffPermissionKey.MANAGE_APPEARANCE.jsonKey, false),
      )
    }
  }
}

data class StaffPermissionsConfig(
  val supervisor: StaffRolePermissions = StaffRolePermissions(),
  val monitor: StaffRolePermissions = StaffRolePermissions(),
  val assistant: StaffRolePermissions = StaffRolePermissions(),
) {
  fun permissionsForRole(role: String?): StaffRolePermissions = when (role) {
    "admin" -> StaffRolePermissions.allGranted()
    "supervisor" -> supervisor.copy(manageVerifiedBadge = false)
    "monitor" -> monitor.copy(manageVerifiedBadge = false)
    "assistant" -> assistant.copy(manageVerifiedBadge = false)
    else -> StaffRolePermissions(viewUsers = false)
  }

  fun hasRolePermission(role: String?, key: StaffPermissionKey): Boolean {
    if (key.adminOnly) return role == "admin"
    return when (role) {
      "admin" -> true
      "supervisor" -> supervisor.isGranted(key)
      "monitor" -> monitor.isGranted(key)
      "assistant" -> assistant.isGranted(key)
      else -> false
    }
  }

  fun withRolePermissions(role: String, permissions: StaffRolePermissions): StaffPermissionsConfig {
    val sanitized = permissions.copy(manageVerifiedBadge = false)
    return when (role) {
      "supervisor" -> copy(supervisor = sanitized)
      "monitor" -> copy(monitor = sanitized)
      "assistant" -> copy(assistant = sanitized)
      else -> this
    }
  }

  fun toJsonString(): String = JSONObject()
    .put("version", 1)
    .put("supervisor", supervisor.toJson())
    .put("monitor", monitor.toJson())
    .put("assistant", assistant.toJson())
    .toString()

  companion object {
    val CONFIGURABLE_ROLES: List<Pair<String, String>> = listOf(
      "supervisor" to "المشرف",
      "monitor" to "المراقب",
      "assistant" to "المساعد",
    )

    fun roleTitle(role: String): String = when (role) {
      "admin" -> "الأدمن العام"
      "supervisor" -> "المشرف"
      "monitor" -> "المراقب"
      "assistant" -> "المساعد"
      else -> role
    }

    fun fromJsonString(raw: String?): StaffPermissionsConfig {
      val clean = raw?.trim().orEmpty()
      if (clean.isBlank() || !clean.startsWith("{")) return StaffPermissionsConfig()
      return runCatching {
        val root = JSONObject(clean)
        StaffPermissionsConfig(
          supervisor = StaffRolePermissions.fromJson(root.optJSONObject("supervisor")),
          monitor = StaffRolePermissions.fromJson(root.optJSONObject("monitor")),
          assistant = StaffRolePermissions.fromJson(root.optJSONObject("assistant")),
        )
      }.getOrDefault(StaffPermissionsConfig())
    }
  }
}
