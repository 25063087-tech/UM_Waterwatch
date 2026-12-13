package my.edu.um.waterwatch.observe

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * State holder for the observation flow opened from the Log destination.
 */
@HiltViewModel
class ObservationViewModel @Inject constructor() : ViewModel()
