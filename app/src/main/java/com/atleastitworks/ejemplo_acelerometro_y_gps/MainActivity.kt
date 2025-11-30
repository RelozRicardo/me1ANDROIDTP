package com.atleastitworks.ejemplo_acelerometro_y_gps

// IMPORTS: Bring in necessary Android classes for sensors, location, UI, and permissions
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.graphics.Matrix
private const val CALIB_SAMPLES = 100
private const val CALIB_CONSTANT = 1.0

/**
 * MainActivity class that handles displaying accelerometer and GPS sensor readings.
 * 
 * Key Kotlin concepts:
 * - Class inheritance: `: AppCompatActivity()` means this class extends AppCompatActivity
 *   (In Python: class MainActivity(AppCompatActivity))
 * - Interface implementation: `, SensorEventListener, LocationListener` means we implement multiple interfaces
 *   (In Python: class MainActivity(AppCompatActivity, SensorEventListener, LocationListener))
 */
class MainActivity : AppCompatActivity(), SensorEventListener, LocationListener {
    
    // ===== PROPERTY DECLARATIONS FOR ACCELEROMETER =====
    
    /**
     * sensorManager: lateinit means "initialize later"
     * - 'private' restricts access to this class only
     * - 'lateinit' tells Kotlin we'll initialize this property before using it
     * - This avoids null checking since we guarantee it will be initialized
     * 
     * Python equivalent:
     *   self.sensorManager = None  # Will be set later
     */
    private lateinit var sensorManager: SensorManager
    
    /**
     * accelerometer: Using nullable type (Sensor?)
     * - The '?' means this can be null (device might not have accelerometer)
     * - '= null' initializes it to null
     * - Without '?', Kotlin wouldn't allow null values
     * 
     * Python equivalent:
     *   self.accelerometer: Optional[Sensor] = None
     */
    private var accelerometer: Sensor? = null

    private var sensorMag: Sensor? = null

    private var sensorTemp: Sensor? = null

    /**
     * TextView references for displaying accelerometer values
     * Using lateinit since we know they'll be initialized in onCreate()
     */
    private lateinit var accelXValue: TextView
    private lateinit var accelYValue: TextView
    private lateinit var accelZValue: TextView
    private lateinit var accelImage: ImageView
    private lateinit var mod_g_text: TextView

     // ===== EXPONENTIAL MOVING AVERAGE (EMA) FOR ACCELEROMETER SMOOTHING =====
     private lateinit var calibrationButton: Button
     
     /**
      * EMA Initialization and State Tracking:
      * 
      * - mInitialized: Flag to track whether EMA has been initialized with first readings
      * - alpha_decay: Smoothing factor for EMA (0.25 = 25% current, 75% historical)
      * - mLastX/Y/Z: Previous sensor readings, used to calculate deltas
      * - ema_x/y/z: Accumulated weighted sum for each axis
      * - ema_count_x/y/z: Accumulated weight sum for each axis (normalization factor)
      * 
      * The EMA provides adaptive smoothing that filters noise while maintaining responsiveness
      * by weighting recent changes more heavily than older data.
      */
     private var mInitialized = false
     private val alpha_decay = 0.25
     private var mLastX = 0.0
     private var mLastY = 0.0
     private var mLastZ = 0.0
     private var ema_x = 0.0
     private var ema_y = 0.0
     private var ema_z = 0.0
     private var ema_count_x = 0.0
     private var ema_count_y = 0.0
     private var ema_count_z = 0.0
     
     /**
      * Noise Calibration System:
      * 
      * - CALIBRATION_FLAG: Toggles between normal operation and calibration mode
      * - NOISE_X/Y/Z: Adaptive noise thresholds for each axis (initially 0.02 m/s²)
      *   Values below these thresholds are ignored as sensor noise
      * - calib_count: Counter for the number of samples collected during calibration
      * 
      * During calibration, the device must remain stationary. The system measures
      * natural sensor variations to establish baseline noise levels specific to
      * the device's characteristics and current environmental conditions.
      */
     private var CALIBRATION_FLAG = false
     private var NOISE_X = 0.02
     private var NOISE_Y = 0.02
     private var NOISE_Z = 0.02
     private var calib_count = 0


    // ===== PROPERTY DECLARATIONS FOR GPS/LOCATION =====
    
    /**
     * locationManager: System service for GPS and location updates
     * - Provides access to device location providers (GPS, network, etc.)
     * 
     * Python equivalent:
     *   self.locationManager = None  # Will be set later
     */
    private lateinit var locationManager: LocationManager
    
    /**
     * GPS UI element references
     * - gps_status: Shows "Getting location..." or "GPS Ready"
     * - latitude_value, longitude_value: Display coordinates
     * - accuracy_value: Shows location accuracy in meters
     */
    private lateinit var gpsStatus: TextView
    private lateinit var latitudeValue: TextView
    private lateinit var longitudeValue: TextView
    private lateinit var accuracyValue: TextView

    private lateinit var botonGPS: Button
    private lateinit var txtMagnetometro: TextView

    private lateinit var btnActivarSensores: Button
    private lateinit var txtTemperatura: TextView
    private lateinit var txtTempBateria: TextView

    /**
     * Permission request code constant
     * - Used to identify which permission request the user is responding to
     * - Can have multiple permission requests with different codes
     * 
     * Python equivalent:
     *   PERMISSION_REQUEST_CODE = 100
     */
    companion object {
        private const val PERMISSION_REQUEST_CODE = 100
    }
    
    /**
     * onCreate() - Called when activity is first created
     * 
     * Kotlin function syntax:
     * - 'override' means we're implementing a parent class method
     * - 'fun' is the keyword for functions (like 'def' in Python)
     * - 'savedInstanceState: Bundle?' is a nullable parameter
     *   Python equivalent: savedInstanceState: Optional[Bundle] = None
     * 
     * This is where we:
     * 1. Set up the UI
     * 2. Initialize sensors and location manager
     * 3. Request permissions from user
     */
    private val sensorEventListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val temp = event.values[0]
            txtTemperatura.text = "Temp Ambiente: ${temp} °C"
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        // Always call parent class version first
        super.onCreate(savedInstanceState)
        
        // Enable edge-to-edge display (modern Android look)
        enableEdgeToEdge()
        
        // Load UI from XML layout file
        setContentView(R.layout.activity_main)

        // Handle system bars (status bar, navigation bar) padding
        // Lambda function: { v, insets -> ... } is Kotlin's lambda syntax
        // Python equivalent:
        //   def handle_insets(v, insets): ...
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        
        // ===== INITIALIZE ACCELEROMETER UI ELEMENTS =====
        accelXValue = findViewById(R.id.accelX_value)
        accelYValue = findViewById(R.id.accelY_value)
        accelZValue = findViewById(R.id.accelZ_value)
         accelImage = findViewById(R.id.arrow_viewer)
         mod_g_text = findViewById(R.id.modulo_g_text)

         // ===== INITIALIZE CALIBRATION BUTTON =====
         // This button allows users to calibrate the noise thresholds for the accelerometer
         val boton_cal = findViewById<Button?>(R.id.cal_button)

         boton_cal.setOnClickListener(object : View.OnClickListener {
             override fun onClick(v: View?) {
                 calibrateNoise()
             }
         })
        
        // ===== INITIALIZE GPS UI ELEMENTS =====
        gpsStatus = findViewById(R.id.gps_status)
        latitudeValue = findViewById(R.id.latitude_value)
        longitudeValue = findViewById(R.id.longitude_value)
        accuracyValue = findViewById(R.id.accuracy_value)
        botonGPS = findViewById(R.id.botonGPS)

        // ===== INITIALIZE ACCELEROMETER SENSOR SYSTEM =====
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        
        if (accelerometer == null) {
            accelXValue.text = "No accelerometer"
        }
        
        // ===== INITIALIZE GPS LOCATION SYSTEM =====

        // LocationManager is the system service for accessing GPS and location data
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        
        // ===== REQUEST GPS PERMISSIONS =====
        // On Android 6.0+, permissions marked as "dangerous" must be requested at runtime
        // These are different from "normal" permissions which are granted at install time
        requestLocationPermissions()
        botonGPS.setOnClickListener {
            startGPS()
        }
        // ===== INITIALIZE MAGMETISMO Y TEMPERATURA UI ELEMENTS =====
        txtMagnetometro = findViewById(R.id.txtMagnetometro)
        txtTemperatura = findViewById(R.id.txtTemperatura)
        txtTempBateria = findViewById(R.id.txtTempBateria)
        // Botón
        btnActivarSensores = findViewById(R.id.btnActivarSensores)

        // Sensor Manager
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensorMag  = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        sensorTemp = sensorManager.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE)

        // Evento del botón
        btnActivarSensores.setOnClickListener {
            activarSensores()
        }
    }

    private fun activarSensores() {
        sensorMag?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }

        if (sensorTemp == null) {
            txtTemperatura.text = "Temp Ambiente: No hay Sensor"
        } else {
            // Si hay sensor, lo empezamos a escuchar
            sensorManager.registerListener(sensorEventListener, sensorTemp, SensorManager.SENSOR_DELAY_NORMAL)
        }
        val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus = registerReceiver(null, intentFilter)
        val temp = batteryStatus?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val tempC = temp / 10.0
        txtTempBateria.text = "Temp Batería: ${temp / 10.0} °C"
        updateTermometro(tempC)
    }
    private fun updateTermometro(temp: Double) {
        val img = findViewById<ImageView>(R.id.imgTermometroBateria)

        when {
            temp < 10 -> img.setImageResource(R.drawable.termometro_frio)
            temp < 25 -> img.setImageResource(R.drawable.termometro_normal)
            temp < 40 -> img.setImageResource(R.drawable.termometro_moderado)
            else      -> img.setImageResource(R.drawable.termometro_extremo)
        }
    }
    private fun startGPS() {
        try {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                2000,    // cada 2 segundos
                10f,      // cada 2 metros
                locationListener
            )
            gpsStatus.text = "Buscando señal..."
        } catch (e: SecurityException) {
            gpsStatus.text = "No tiene permisos"
        }
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            gpsStatus.text = "GPS ACTIVO"
            latitudeValue.text = "Latitud: ${location.latitude}"
            longitudeValue.text = "Longitud: ${location.longitude}"
            accuracyValue.text = "Precisión: ${location.accuracy} m"
            val latMin = -90.0
            val latMax = 90.0
            val lonMin = -180.0
            val lonMax = 180.0

            val imageView = findViewById<ImageView>(R.id.mapImage)
            val drawable = imageView.drawable
            val imgWidth = drawable.intrinsicWidth
            val imgHeight = drawable.intrinsicHeight

            val posX = ((location.longitude - lonMin) / (lonMax - lonMin)) * imgWidth
            val posY = ((location.latitude - latMin) / (latMax - latMin)) * imgHeight

            val matrix = Matrix()
            matrix.postScale(10f, 10f, posX.toFloat(), posY.toFloat()) // Zoom x2 hacia el punto
            imageView.scaleType = ImageView.ScaleType.MATRIX
            imageView.imageMatrix = matrix
        }
    }
     /**
      * calibrateNoise() - Start the noise calibration process
      * 
      * This function initiates calibration mode where the accelerometer collects
      * baseline noise measurements while the device is held stationary.
      * These measurements are used to establish noise thresholds for each axis.
      */
     private fun calibrateNoise() {
         val context = getApplicationContext()
         val text: CharSequence = "Calibrating, do not move the device."
         val duration = Toast.LENGTH_LONG

         val toast = Toast.makeText(context, text, duration)
         toast.show()

         CALIBRATION_FLAG = true
     }
    /**
     * requestLocationPermissions() - Request GPS permissions from user
     * 
     * This function handles the runtime permission request pattern on Android 6.0+
     * The process:
     * 1. Check if permission already granted
     * 2. If not, show permission dialog to user
     * 3. Handle user response in onRequestPermissionsResult()
     * 
     * Python equivalent (pseudo-code):
     *   def request_location_permissions(self):
     *       if not self.is_permission_granted(...):
     *           self.request_permission_dialog(...)
     */
    private fun requestLocationPermissions() {
        // ===== CHECK IF PERMISSIONS ALREADY GRANTED =====
        // ContextCompat.checkSelfPermission() returns PERMISSION_GRANTED or PERMISSION_DENIED
        // 
        // Python equivalent:
        //   if self.checkSelfPermission(...) != PackageManager.PERMISSION_GRANTED:
        if (ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            // ===== PERMISSION NOT GRANTED - REQUEST FROM USER =====
            // ActivityCompat.requestPermissions() shows a dialog to user
            // Parameters:
            // - this = the activity requesting permission
            // - arrayOf(...) = array of permissions to request
            // - PERMISSION_REQUEST_CODE = identifier for this request
            // 
            // Python equivalent:
            //   ActivityCompat.requestPermissions(self, [ACCESS_FINE_LOCATION], PERMISSION_REQUEST_CODE)
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                PERMISSION_REQUEST_CODE
            )
        } else {
            // Permission already granted, we can start listening to GPS
            startLocationUpdates()
        }
    }
    
    /**
     * onRequestPermissionsResult() - Called when user responds to permission dialog
     * 
     * This is a callback that fires after the permission dialog is dismissed.
     * The requestCode tells us which permission request this response is for.
     * 
     * Parameters:
     * - requestCode: The request identifier we provided in requestPermissions()
     * - permissions: Array of permission names
     * - grantResults: Array of grant results (PERMISSION_GRANTED or PERMISSION_DENIED)
     * 
     * Python equivalent:
     *   def on_request_permissions_result(self, request_code, permissions, grant_results):
     *       if request_code == self.PERMISSION_REQUEST_CODE:
     *           if grant_results[0] == PERMISSION_GRANTED:
     */
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        // Always call parent implementation first
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        
        // Check if this response is for our location permission request
        // Use 'when' (similar to switch statement) to handle different request codes
        // Python equivalent: if request_code == ...
        when (requestCode) {
            PERMISSION_REQUEST_CODE -> {
                // grantResults[0] contains the result for the first permission
                // PackageManager.PERMISSION_GRANTED is a constant (value 0)
                // 
                // Python equivalent:
                //   if grant_results[0] == PackageManager.PERMISSION_GRANTED:
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    // User granted permission - start listening to GPS
                    gpsStatus.text = "Status: GPS permission granted"
                    startLocationUpdates()
                } else {
                    // User denied permission - show message
                    gpsStatus.text = "Status: GPS permission denied"
                }
            }
        }
    }
    
    /**
     * startLocationUpdates() - Begin listening to GPS location updates
     * 
     * This function requests location updates from the LocationManager.
     * Android will call our onLocationChanged() callback whenever GPS data updates.
     * 
     * Python equivalent:
     *   def start_location_updates(self):
     *       self.locationManager.requestLocationUpdates(...)
     */
    private fun startLocationUpdates() {
        // ===== CHECK PERMISSION BEFORE REQUESTING UPDATES =====
        // Even though we requested permission, we must check again before calling
        // requestLocationUpdates() - this is Android security requirement
        // 
        // Python equivalent:
        //   if self.check_permission(...) == PERMISSION_GRANTED:
        if (ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            // ===== REQUEST LOCATION UPDATES FROM GPS PROVIDER =====
            // Parameters:
            // - LocationManager.GPS_PROVIDER = use GPS satellite data
            // - 5000 = minimum time between updates (5000ms = 5 seconds)
            // - 10f = minimum distance between updates (10 meters)
            // - this = the LocationListener to call (MainActivity implements LocationListener)
            // 
            // Python equivalent:
            //   self.locationManager.requestLocationUpdates(
            //       provider=LocationManager.GPS_PROVIDER,
            //       min_time=5000,
            //       min_distance=10,
            //       listener=self
            //   )
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                5000,  // Minimum 5 seconds between updates
                10f,   // Minimum 10 meters distance between updates
                this   // 'this' refers to MainActivity (which implements LocationListener)
            )
            gpsStatus.text = "Status: Listening to GPS..."
        }
    }
    /**
     * onResume() - Called when activity becomes visible to user
     * 
     * This is the RIGHT place to:
     * - Start listening to sensors (uses battery)
     * - Resume continuous operations
     * 
     * Why here? Because onResume() is called after onCreate() AND
     * every time user returns to this activity from another screen
     */
    override fun onResume() {
        // Call parent class version first
        super.onResume()
        
        // ===== REGISTER ACCELEROMETER LISTENER =====
        // 'accelerometer?.let { }' is Kotlin's safe call operator
        // - If accelerometer is not null, execute the block
        // - 'it' inside refers to the accelerometer object
        // 
        // Python equivalent:
        //   if self.accelerometer is not None:
        //       self.sensorManager.registerListener(...)
        accelerometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }

        // ===== REGISTER GPS LISTENER =====
        // Check permission again before requesting updates
        if (ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startLocationUpdates()
        }
    }
    /**
     * onPause() - Called when activity is NOT visible to user
     * 
     * This is the RIGHT place to:
     * - Stop listening to sensors (saves battery!)
     * - Pause continuous operations
     * 
     * IMPORTANT: Not unregistering sensors/location will drain device battery quickly
     */
    override fun onPause() {
        // Call parent class version first
        super.onPause()
        
        // ===== UNREGISTER ACCELEROMETER LISTENER =====
        // Stop listening to sensor events to save battery
        sensorManager.unregisterListener(this)
        
        // ===== UNREGISTER GPS LISTENER =====
        // Stop listening to location updates to save battery
        locationManager.removeUpdates(this)
        if (sensorTemp != null)
            sensorManager.unregisterListener(sensorEventListener)
    }

    fun updateAccelerometerReading(x: Double, y: Double, z: Double){
        accelXValue.text = String.format("%.2f m/s²", x)
        accelYValue.text = String.format("%.2f m/s²", y)
        accelZValue.text = String.format("%.2f m/s²", z)

        val mod_g = sqrt((z.pow(2)+y.pow(2)+x.pow(2)))

        mod_g_text.text = String.format("Current G module is: %.2f m/s²", mod_g)
    }
    
    /**
     * onSensorChanged() - Called whenever accelerometer readings change
     * 
     * This is a callback method from SensorEventListener interface.
     * Android calls this automatically when accelerometer data updates.
     * 
     * Parameters:
     * - event: Contains sensor type and sensor values (X, Y, Z accelerations)
     * - The '?' means event can be null
     *   Python equivalent: event: Optional[SensorEvent] = None
     */
    override fun onSensorChanged(event: SensorEvent?) {
        // ===== SAFE NULL CHECK & TYPE CHECK =====
        // 'event?.sensor?.type' is called "safe navigation"
        // - If event is null, this returns null and condition is false
        // 
        // Python equivalent:
        //   if event and event.sensor and event.sensor.type == Sensor.TYPE_ACCELEROMETER:
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            // Extract the three acceleration values
            // event.values is a float array: [X, Y, Z]
            val x = event.values[0].toDouble()  // X-axis acceleration
            val y = event.values[1].toDouble()  // Y-axis acceleration
            val z = event.values[2].toDouble()  // Z-axis acceleration



            // ===== PROCESS SENSOR DATA =====
            if (!mInitialized) {
                mLastX = x
                ema_x = 0.0
                mLastY = y
                ema_y = 0.0
                mLastZ = z
                ema_z = 0.0

                ema_count_x = 0.0
                ema_count_y = 0.0
                ema_count_z = 0.0

                updateAccelerometerReading(ema_x, ema_y, ema_z)

                mInitialized = true
             } else if (!CALIBRATION_FLAG) {
                 // ===== UPDATE EXPONENTIAL MOVING AVERAGE =====
                 // Apply EMA update only when we detect a change beyond the noise floor (empirically determined).
                 // This prevents noise from affecting the smoothed readings.
                 // 
                 // The EMA formula is: EMA_new = current_value + (1 - alpha) * EMA_old
                 // This weighted average approach ensures smooth transitions while maintaining responsiveness.
                 
                 if (abs(mLastX - x) > NOISE_X) {
                     // X-axis: Apply exponential weighted average only if change exceeds noise threshold
                     ema_x = x + (1 - alpha_decay) * ema_x
                     ema_count_x = 1 + (1 - alpha_decay) * ema_count_x
                 }
                 mLastX = x
                 
                 if (abs(mLastY - y) > NOISE_Y) {
                     // Y-axis: Apply exponential weighted average only if change exceeds noise threshold
                     ema_y = y + (1 - alpha_decay) * ema_y
                     ema_count_y = 1 + (1 - alpha_decay) * ema_count_y
                 }
                 mLastY = y
                 
                 if (abs(mLastZ - z) > NOISE_Z) {
                     // Z-axis: Apply exponential weighted average only if change exceeds noise threshold
                     ema_z = z + (1 - alpha_decay) * ema_z
                     ema_count_z = 1 + (1 - alpha_decay) * ema_count_z
                 }
                 mLastZ = z

                 // ===== CALCULATE NORMALIZED EMA VALUES =====
                 // Normalize the accumulated EMA by dividing by the weight count
                 // This gives us the final smoothed acceleration values for display
                 val use_x = ema_x / ema_count_x
                 val use_y = ema_y / ema_count_y
                 val use_z = ema_z / ema_count_z

                 val centershake = 2.0.toFloat()
                 val midshake = 4.0.toFloat()
                // ===== UPDATE UI WITH SENSOR DATA =====
                updateAccelerometerReading(use_x, use_y, use_z)
                if ( (-centershake<=y) and (y<=centershake) and (-centershake<=x) and (x<=centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_centro)
                }

                else if ( (centershake<y) and (y<=midshake) and (-centershake<x) and (x<centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_nmin)      //NORTE
                } else if ( (midshake<y) and (-centershake<x) and (x<centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_nmax)
                }

                else if ( (-midshake<=y) and (y<-centershake) and (-centershake<x) and (x<centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_smin)      //SUR
                } else if ( (y<-midshake) and (-centershake<x) and (x<centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_smax)
                }

                else if ( (centershake<x) and (x<=midshake) and (-centershake<y) and (y<centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_emin)      //ESTE
                } else if ( (midshake<x) and (-centershake<y) and (y<centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_emax)
                }

                else if ( (-midshake<=x) and (x<-centershake) and (-centershake<y) and (y<centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_omin)      //OESTE
                } else if ( (x<-midshake) and (-centershake<y) and (y<centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_omax)
                }

                else if ( (centershake<x) and (x<=midshake) and (centershake<y) and (y<=midshake) ) {
                    accelImage.setImageResource(R.drawable.shake_nemin)     //NORESTE
                } else if ( (midshake<x) and (midshake<y) ) {
                    accelImage.setImageResource(R.drawable.shake_nemax)
                }

                else if ( (-midshake<=x) and (x<-centershake) and (centershake<y) and (y<=midshake) ) {
                    accelImage.setImageResource(R.drawable.shake_nomin)     //NOROESTE
                } else if ( (x<-midshake) and (midshake<y)) {
                    accelImage.setImageResource(R.drawable.shake_nomax)
                }

                else if ( (centershake<x) and (x<=midshake) and (-midshake<=y) and (y<-centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_semin)     //SURESTE
                } else if ( (midshake<x) and (-midshake<y) ) {
                    accelImage.setImageResource(R.drawable.shake_semax)
                }

                else if ( (-midshake<=x) and (x<-centershake) and (-midshake<=y) and (y<-centershake) ) {
                    accelImage.setImageResource(R.drawable.shake_somin)     //SUROESTE
                } else if ( (x<-midshake) and (-midshake<y)) {
                    accelImage.setImageResource(R.drawable.shake_somax)
                }


             } else {
                 // ===== CALIBRATION MODE: COLLECT BASELINE NOISE MEASUREMENTS =====
                 // During calibration, the device is held stationary to measure baseline noise
                 // This noise profile is used to set thresholds for real motion detection
                 
                 if (calib_count == 0) {
                     // Initialize the running average with the first sample
                     // Calculate the initial deviation between the last reading and current reading
                     ema_x = abs(mLastX - x)
                     ema_y = abs(mLastY - y)
                     ema_z = abs(mLastZ - z)

                     mLastX = x
                     mLastY = y
                     mLastZ = z
                 } else {
                     // Calculate running average of sensor deviations
                     // Since the device remains stationary during calibration (must not be moved),
                     // we compute a simple arithmetic mean of the absolute deviations
                     // This represents the natural noise floor of the sensor in its current state
                     ema_x = (((calib_count * ema_x) + abs(mLastX - x)) / (calib_count + 1))
                     ema_y = (((calib_count * ema_x) + abs(mLastY - y)) / (calib_count + 1))
                     ema_z = (((calib_count * ema_x) + abs(mLastZ - z)) / (calib_count + 1))
                     mLastX = x
                     mLastY = y
                     mLastZ = z
                     // This is called "Running Moving Average (RMA)" or cumulative average
                     // Formula: new_avg = ((n * old_avg) + new_value) / (n + 1)
                     // We use this form because calib_count starts at 0 instead of 1,
                     // which aligns with our index counter
                 }
                 // ===== FINALIZE CALIBRATION AND UPDATE THRESHOLDS =====
                 if (calib_count > CALIB_SAMPLES) {
                     // Assign the newly calculated noise thresholds
                     // These values define the minimum deviation required to register as real motion
                     NOISE_X = ema_x * CALIB_CONSTANT
                     NOISE_Y = ema_y * CALIB_CONSTANT
                     NOISE_Z = ema_z * CALIB_CONSTANT
                     // Reset the calibration counter for next calibration cycle
                     calib_count = 0
                     // Exit calibration state - return to normal operation
                     CALIBRATION_FLAG = false
                     // Reset initialization flag to reinitialize the EMA with new noise thresholds
                     // This ensures the smoothing algorithm adapts to the new calibration
                     mInitialized = false

                     // Display the calibrated noise thresholds to the user
                     val context = getApplicationContext()
                     val text: CharSequence = "Noise Floor - X: " + String.format(
                         "%.4f",
                         NOISE_X
                     ) + " | Y: " + String.format(
                         "%.4f",
                         NOISE_Y
                     ) + " | Z: " + String.format("%.4f", NOISE_Z) + " m/s²"
                     val duration = Toast.LENGTH_LONG
                     val toast = Toast.makeText(context, text, duration)
                     toast.show()
                }

                calib_count++
            }
        }
        if (event?.sensor?.type == Sensor.TYPE_MAGNETIC_FIELD) {
            txtMagnetometro.text = "Magnetómetro: ${event.values[0]} uT"
        }
        if (event?.sensor?.type == Sensor.TYPE_AMBIENT_TEMPERATURE) {
            txtTemperatura.text = "Temperatura: ${event.values[0]} °C"
        }
    }
    
    /**
     * onAccuracyChanged() - Called when sensor accuracy changes
     * 
     * This is a callback method from SensorEventListener interface.
     * We don't need to do anything here, but must implement it.
     * 
     * Parameters:
     * - sensor: Which sensor's accuracy changed
     * - accuracy: New accuracy level (0-3, where 3 is best)
     *   Python equivalent: def on_accuracy_changed(self, sensor: Optional[Sensor], accuracy: int):
     */
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Empty - interface requires implementation
    }
    
    /**
     * onLocationChanged() - Called whenever GPS location updates
     * 
     * This is a callback method from LocationListener interface.
     * Android calls this automatically when a new location is determined.
     * 
     * Parameters:
     * - location: Contains latitude, longitude, accuracy, altitude, etc.
     *   Python equivalent: def on_location_changed(self, location: Location):
     */
    override fun onLocationChanged(location: Location) {
        // ===== EXTRACT GPS COORDINATES =====
        // location.latitude = North/South position (-90 to +90)
        // location.longitude = East/West position (-180 to +180)
        // location.accuracy = horizontal accuracy in meters
        // 
        // Python equivalent:
        //   lat = location.latitude
        //   lon = location.longitude
        //   accuracy = location.accuracy
        val latitude = location.latitude
        val longitude = location.longitude
        val accuracy = location.accuracy
        
        // ===== UPDATE UI WITH GPS DATA =====
        // String.format() with %.6f gives 6 decimal places for coordinates
        // This provides ~0.1 meter precision
        // 
        // Python equivalent:
        //   f"{latitude:.6f}"
        latitudeValue.text = String.format("%.6f", latitude)
        longitudeValue.text = String.format("%.6f", longitude)
        accuracyValue.text = String.format("%.2f m", accuracy)
        gpsStatus.text = "Status: GPS Ready"
    }
    
    /**
     * onProviderEnabled() - Called when GPS provider is enabled
     * 
     * This callback fires when user enables GPS in device settings.
     * 
     * Parameter:
     * - provider: Name of the provider (e.g., "gps", "network")
     *   Python equivalent: def on_provider_enabled(self, provider: str):
     */
    override fun onProviderEnabled(provider: String) {
        // Provider enabled - could update UI if needed
        gpsStatus.text = "Status: $provider enabled"
    }
    
    /**
     * onProviderDisabled() - Called when GPS provider is disabled
     * 
     * This callback fires when user disables GPS in device settings.
     * 
     * Parameter:
     * - provider: Name of the provider that was disabled
     *   Python equivalent: def on_provider_disabled(self, provider: str):
     */
    override fun onProviderDisabled(provider: String) {
        // Provider disabled - update UI to show no GPS available
        gpsStatus.text = "Status: $provider disabled - GPS not available"
    }

}
