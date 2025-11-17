package com.example.felipeoyarcerecuperativo;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity implements SensorEventListener, LocationListener {

    private EditText editTextNombre;
    private Button btnIniciarRegistro;
    private Button btnDetenerRegistro;
    private TextView tvEstado;

    private SensorManager sensorManager;
    private Sensor accelerometer;

    private LocationManager locationManager;
    private Location locationInicio, locationFin;

    private boolean registroIniciado = false;
    private float lastX, lastY, lastZ;
    private long lastUpdate = 0;
    private static final int SHAKE_THRESHOLD = 600;
    private String actividadDetectada = "Reposo";

    private DatabaseReference databaseReference;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        editTextNombre = findViewById(R.id.editTextNombre);
        btnIniciarRegistro = findViewById(R.id.btnIniciarRegistro);
        btnDetenerRegistro = findViewById(R.id.btnDetenerRegistro);
        tvEstado = findViewById(R.id.tvEstado);

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        databaseReference = FirebaseDatabase.getInstance().getReference("registros");

        btnIniciarRegistro.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                iniciarRegistro();
            }
        });

        btnDetenerRegistro.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                detenerRegistro();
            }
        });
    }

    private void iniciarRegistro() {
        String nombre = editTextNombre.getText().toString();
        if (nombre.isEmpty()) {
            Toast.makeText(MainActivity.this, "Por favor, ingrese su nombre", Toast.LENGTH_SHORT).show();
            return;
        }

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
            return;
        }

        registroIniciado = true;
        tvEstado.setText("Registro iniciado");
        Toast.makeText(MainActivity.this, "Registro iniciado para " + nombre, Toast.LENGTH_SHORT).show();

        sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL);
        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0, this);
        locationInicio = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
    }

    private void detenerRegistro() {
        if (!registroIniciado) {
            return;
        }
        registroIniciado = false;

        sensorManager.unregisterListener(this);
        locationManager.removeUpdates(this);
        locationFin = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);

        float distancia = 0;
        if (locationInicio != null && locationFin != null) {
            distancia = locationInicio.distanceTo(locationFin);
        }

        if (distancia < 20) {
            tvEstado.setText("Actividad no registrada. Distancia menor a 20 metros.");
        } else {
            String registro = "Usuario: " + editTextNombre.getText().toString() + "\n"
                    + "Actividad: " + actividadDetectada + "\n"
                    + "Distancia: " + distancia + " metros";
            tvEstado.setText(registro);

            Map<String, Object> data = new HashMap<>();
            data.put("usuario", editTextNombre.getText().toString());
            data.put("actividadDetectada", actividadDetectada);
            data.put("latInicio", locationInicio != null ? locationInicio.getLatitude() : 0);
            data.put("lonInicio", locationInicio != null ? locationInicio.getLongitude() : 0);
            data.put("latFin", locationFin != null ? locationFin.getLatitude() : 0);
            data.put("lonFin", locationFin != null ? locationFin.getLongitude() : 0);
            data.put("distanciaAprox", distancia);
            data.put("timestamp", System.currentTimeMillis());

            databaseReference.push().setValue(data);
            Toast.makeText(MainActivity.this, "Registro guardado en Firebase", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        Sensor mySensor = event.sensor;

        if (mySensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            long curTime = System.currentTimeMillis();

            if ((curTime - lastUpdate) > 100) {
                long diffTime = (curTime - lastUpdate);
                lastUpdate = curTime;

                float x = event.values[0];
                float y = event.values[1];
                float z = event.values[2];

                float speed = Math.abs(x + y + z - lastX - lastY - lastZ) / diffTime * 10000;

                if (speed > SHAKE_THRESHOLD) {
                    actividadDetectada = "En Movimiento";
                } else {
                    actividadDetectada = "Reposo";
                }

                lastX = x;
                lastY = y;
                lastZ = z;
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {

    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        if (registroIniciado) {
            if (locationInicio == null) {
                locationInicio = location;
            }
            locationFin = location;
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 1) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                iniciarRegistro();
            } else {
                Toast.makeText(this, "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
