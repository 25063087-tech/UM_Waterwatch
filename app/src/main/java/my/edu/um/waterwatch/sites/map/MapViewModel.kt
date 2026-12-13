package my.edu.um.waterwatch.sites.map

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * State holder for the map destination.
 *
 * Site data is not loaded here. The map SDK and the site schema are both
 * outside this skeleton.
 */
@HiltViewModel
class MapViewModel @Inject constructor() : ViewModel()
