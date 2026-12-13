package my.edu.um.waterwatch.sites.map

import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.Coordinates

/** Map settings. Change the style or start position here only. */
object MapConfig {
    /** OpenFreeMap Liberty style. Free, no API key, no billing account. */
    const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

    val INITIAL_CENTER = Coordinates(latitude = 3.1209, longitude = 101.6538)
    const val INITIAL_ZOOM = 13.0

    /** Zoom used when the camera moves to a single point, such as a marker. */
    const val FOCUS_ZOOM = 16.0

    const val CAMERA_ANIMATION_MS = 800
}

/**
 * TEMPORARY DEMO DATA. Remove when real sites come from [my.edu.um.waterwatch.sites.SiteRepository].
 *
 * This is not a UM monitoring site. It sits at the initial map centre so it
 * adds no new coordinate to the project.
 */
object DemoMapMarkers {
    val TEST_MARKER = MapMarker(
        id = "demo-test-marker",
        titleRes = R.string.map_test_marker_title,
        descriptionRes = R.string.map_test_marker_description,
        position = MapConfig.INITIAL_CENTER,
    )

    val ALL = listOf(TEST_MARKER)
}
