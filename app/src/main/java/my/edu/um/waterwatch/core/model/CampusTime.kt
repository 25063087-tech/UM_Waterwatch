package my.edu.um.waterwatch.core.model

import java.time.ZoneId

/** The campus calendar. Days, weeks and event times use it even when the phone is set to another zone. */
val CAMPUS_ZONE: ZoneId = ZoneId.of("Asia/Kuala_Lumpur")
