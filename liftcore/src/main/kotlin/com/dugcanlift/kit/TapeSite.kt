package com.dugcanlift.kit

/**
 * A tape-measure site, in the order every build lists them, with its label, its SHARE-FORMAT wire
 * code (a day's `tm`) and its BACKUP-FORMAT name (`data.tape`). The Kotlin twin of the iOS kit's
 * `TapeSite`, checked against dugcanlift-kit's `data/tape-sites.json`. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`, item 25.
 *
 * Inches on the wire and in the backup, always, rounded to 0.01: a centimeter reading survives a
 * round trip to 0.1 cm.
 */
enum class TapeSite(val label: String, val wireCode: String, val backupName: String) {
    NECK("Neck", "n", "neck"),
    SHOULDERS("Shoulders", "sh", "shoulders"),
    CHEST("Chest", "ch", "chest"),
    WAIST("Waist", "wa", "waist"),
    HIPS("Hips", "hi", "hips"),
    LEFT_ARM("Left arm", "la", "leftArm"),
    RIGHT_ARM("Right arm", "ra", "rightArm"),
    LEFT_FOREARM("Left forearm", "lf", "leftForearm"),
    RIGHT_FOREARM("Right forearm", "rf", "rightForearm"),
    LEFT_THIGH("Left thigh", "lt", "leftThigh"),
    RIGHT_THIGH("Right thigh", "rt", "rightThigh"),
    LEFT_CALF("Left calf", "lc", "leftCalf"),
    RIGHT_CALF("Right calf", "rc", "rightCalf");

    companion object {
        const val CM_PER_INCH = 2.54

        fun fromWireCode(code: String): TapeSite? = entries.firstOrNull { it.wireCode == code }
        fun fromBackupName(name: String): TapeSite? = entries.firstOrNull { it.backupName == name }

        /** Centimeters to inches, rounded to 0.01 (half away from zero on the shortest decimal). */
        fun inches(centimeters: Double): Double = DecimalText.rounded(centimeters / CM_PER_INCH, 2).toDouble()

        fun centimeters(inches: Double): Double = inches * CM_PER_INCH
    }
}
