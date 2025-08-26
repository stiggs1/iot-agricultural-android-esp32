package com.iotagriculture.app;

import androidx.appcompat.app.AppCompatActivity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {

    private PieChart temperatureChart, humidityChart, moistureChart;
    private TextView connectionStatus, lastUpdate, temperatureValue, humidityValue, moistureValue;
    private EditText etIpAddress;
    private Button btnConnect, btnRefresh;

    private OkHttpClient client;
    private String esp32IpAddress = "192.168.1.100";
    private boolean isConnected = false;
    private Handler mainHandler;
    private ExecutorService executor;

    // Sensor data
    private float temperature = 0;
    private float humidity = 0;
    private float moisture = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        setupCharts();
        setupNetworking();
        setupClickListeners();

        // Start auto-refresh every 5 seconds
        startAutoRefresh();
    }

    private void initViews() {
        temperatureChart = findViewById(R.id.temperatureChart);
        humidityChart = findViewById(R.id.humidityChart);
        moistureChart = findViewById(R.id.moistureChart);

        connectionStatus = findViewById(R.id.connectionStatus);
        lastUpdate = findViewById(R.id.lastUpdate);
        temperatureValue = findViewById(R.id.temperatureValue);
        humidityValue = findViewById(R.id.humidityValue);
        moistureValue = findViewById(R.id.moistureValue);

        etIpAddress = findViewById(R.id.etIpAddress);
        btnConnect = findViewById(R.id.btnConnect);
        btnRefresh = findViewById(R.id.btnRefresh);
    }

    private void setupNetworking() {
        client = new OkHttpClient();
        mainHandler = new Handler(Looper.getMainLooper());
        executor = Executors.newFixedThreadPool(4);
    }

    private void setupClickListeners() {
        btnConnect.setOnClickListener(v -> {
            esp32IpAddress = etIpAddress.getText().toString().trim();
            if (!esp32IpAddress.isEmpty()) {
                connectToESP32();
            } else {
                Toast.makeText(this, "Please enter ESP32 IP address", Toast.LENGTH_SHORT).show();
            }
        });

        btnRefresh.setOnClickListener(v -> fetchSensorData());
    }

    private void setupCharts() {
        setupPieChart(temperatureChart, "Temperature");
        setupPieChart(humidityChart, "Humidity");
        setupPieChart(moistureChart, "Moisture");

        // Initialize with dummy data
        updateTemperatureChart(25.0f);
        updateHumidityChart(60.0f);
        updateMoistureChart(45.0f);
    }

    private void setupPieChart(PieChart chart, String title) {
        chart.setUsePercentValues(true);
        chart.getDescription().setEnabled(false);
        chart.setExtraOffsets(5, 10, 5, 5);
        chart.setDragDecelerationFrictionCoef(0.95f);
        chart.setDrawHoleEnabled(true);
        chart.setHoleColor(Color.WHITE);
        chart.setTransparentCircleColor(Color.WHITE);
        chart.setTransparentCircleAlpha(110);
        chart.setHoleRadius(40f);
        chart.setTransparentCircleRadius(45f);
        chart.setDrawCenterText(true);
        chart.setCenterText(title);
        chart.setCenterTextSize(16f);
        chart.setRotationAngle(0);
        chart.setRotationEnabled(true);
        chart.setHighlightPerTapEnabled(true);
        chart.getLegend().setEnabled(false);
    }

    private void connectToESP32() {
        btnConnect.setEnabled(false);
        btnConnect.setText("Connecting...");

        String url = "http://" + esp32IpAddress + "/status";
        Request request = new Request.Builder()
                .url(url)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    isConnected = false;
                    connectionStatus.setText("Disconnected");
                    connectionStatus.setTextColor(Color.parseColor("#D32F2F"));
                    btnConnect.setEnabled(true);
                    btnConnect.setText("Connect to ESP32");
                    Toast.makeText(MainActivity.this, "Connection failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                runOnUiThread(() -> {
                    if (response.isSuccessful()) {
                        isConnected = true;
                        connectionStatus.setText("Connected");
                        connectionStatus.setTextColor(Color.parseColor("#4CAF50"));
                        btnConnect.setText("Reconnect");
                        Toast.makeText(MainActivity.this, "Connected to ESP32!", Toast.LENGTH_SHORT).show();
                        fetchSensorData();
                    } else {
                        isConnected = false;
                        connectionStatus.setText("Connection Error");
                        connectionStatus.setTextColor(Color.parseColor("#D32F2F"));
                        Toast.makeText(MainActivity.this, "Connection error: " + response.code(), Toast.LENGTH_SHORT).show();
                    }
                    btnConnect.setEnabled(true);
                });
            }
        });
    }

    private void fetchSensorData() {
        if (!isConnected) {
            Toast.makeText(this, "Please connect to ESP32 first", Toast.LENGTH_SHORT).show();
            return;
        }

        String url = "http://" + esp32IpAddress + "/data";
        Request request = new Request.Builder()
                .url(url)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "Failed to fetch data: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String responseBody = response.body().string();
                    parseSensorData(responseBody);
                }
            }
        });
    }

    private void parseSensorData(String jsonData) {
        try {
            JSONObject json = new JSONObject(jsonData);
            temperature = (float) json.getDouble("temperature");
            humidity = (float) json.getDouble("humidity");
            moisture = (float) json.getDouble("moisture");

            runOnUiThread(() -> {
                updateTemperatureChart(temperature);
                updateHumidityChart(humidity);
                updateMoistureChart(moisture);
                updateLastUpdateTime();
                updateValueDisplays();
            });

        } catch (JSONException e) {
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, "Error parsing sensor data", Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void updateTemperatureChart(float temp) {
        List<PieEntry> entries = new ArrayList<>();

        // Create ranges for temperature visualization
        if (temp <= 10) {
            entries.add(new PieEntry(temp, "Cold"));
            entries.add(new PieEntry(50 - temp, "Range"));
        } else if (temp <= 25) {
            entries.add(new PieEntry(temp - 10, "Cool"));
            entries.add(new PieEntry(15, "Optimal Range"));
            entries.add(new PieEntry(50 - temp, "Remaining"));
        } else if (temp <= 35) {
            entries.add(new PieEntry(10, "Cool"));
            entries.add(new PieEntry(15, "Optimal"));
            entries.add(new PieEntry(temp - 25, "Warm"));
            entries.add(new PieEntry(50 - temp, "Remaining"));
        } else {
            entries.add(new PieEntry(10, "Cool"));
            entries.add(new PieEntry(15, "Optimal"));
            entries.add(new PieEntry(10, "Warm"));
            entries.add(new PieEntry(temp - 35, "Hot"));
            entries.add(new PieEntry(Math.max(0, 50 - temp), "Remaining"));
        }

        PieDataSet dataSet = new PieDataSet(entries, "Temperature");
        dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);

        PieData data = new PieData(dataSet);
        data.setValueFormatter(new PercentFormatter());
        temperatureChart.setData(data);
        temperatureChart.invalidate();
    }

    private void updateHumidityChart(float hum) {
        List<PieEntry> entries = new ArrayList<>();

        // Create visualization for humidity percentage
        entries.add(new PieEntry(hum, "Current Humidity"));
        entries.add(new PieEntry(100 - hum, "Remaining"));

        PieDataSet dataSet = new PieDataSet(entries, "Humidity");
        dataSet.setColors(new int[]{Color.parseColor("#2196F3"), Color.parseColor("#E3F2FD")});
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);

        PieData data = new PieData(dataSet);
        data.setValueFormatter(new PercentFormatter());
        humidityChart.setData(data);
        humidityChart.invalidate();
    }

    private void updateMoistureChart(float moist) {
        List<PieEntry> entries = new ArrayList<>();

        // Create visualization for soil moisture
        if (moist < 30) {
            entries.add(new PieEntry(moist, "Dry"));
            entries.add(new PieEntry(100 - moist, "Needs Water"));
        } else if (moist < 70) {
            entries.add(new PieEntry(moist, "Optimal"));
            entries.add(new PieEntry(100 - moist, "Remaining"));
        } else {
            entries.add(new PieEntry(moist, "Wet"));
            entries.add(new PieEntry(100 - moist, "Excess"));
        }

        PieDataSet dataSet = new PieDataSet(entries, "Soil Moisture");

        if (moist < 30) {
            dataSet.setColors(new int[]{Color.parseColor("#FF5722"), Color.parseColor("#FFEBEE")});
        } else if (moist < 70) {
            dataSet.setColors(new int[]{Color.parseColor("#4CAF50"), Color.parseColor("#E8F5E8")});
        } else {
            dataSet.setColors(new int[]{Color.parseColor("#2196F3"), Color.parseColor("#E3F2FD")});
        }

        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(12f);

        PieData data = new PieData(dataSet);
        data.setValueFormatter(new PercentFormatter());
        moistureChart.setData(data);
        moistureChart.invalidate();
    }

    private void updateValueDisplays() {
        temperatureValue.setText(String.format(Locale.getDefault(), "%.1f °C", temperature));
        humidityValue.setText(String.format(Locale.getDefault(), "%.1f %%", humidity));
        moistureValue.setText(String.format(Locale.getDefault(), "%.1f %%", moisture));
    }

    private void updateLastUpdateTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        String currentTime = sdf.format(new Date());
        lastUpdate.setText("Last Update: " + currentTime);
    }

    private void startAutoRefresh() {
        Handler handler = new Handler();
        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                if (isConnected) {
                    fetchSensorData();
                }
                handler.postDelayed(this, 5000); // Refresh every 5 seconds
            }
        };
        handler.post(runnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
