/*
*
* Copyright (c) PLUX S.A., All Rights Reserved.
* (www.plux.info)
*
* This software is the proprietary information of PLUX S.A.
* Use is subject to license terms.
*
*/
package info.plux.pluxapi;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.Manifest;
import android.os.Build;
import android.content.pm.PackageManager;
import android.util.Log;

import java.util.Set;

public class BTHDeviceScan {
    private final String TAG = this.getClass().getSimpleName();

    private Context activityContext;

    private BluetoothAdapter mBtAdapter;
    private BroadcastReceiver mReceiver;

    public BTHDeviceScan(final Context activityContext) {
        this.activityContext = activityContext;

        mBtAdapter = BluetoothAdapter.getDefaultAdapter();

        IntentFilter filter = new IntentFilter(BluetoothDevice.ACTION_FOUND);

        mReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                // When discovery finds a device
                if (BluetoothDevice.ACTION_FOUND.equals(action)) {

                    BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                    int rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI,Short.MIN_VALUE);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activityContext.checkSelfPermission(
                        Manifest.permission.BLUETOOTH_CONNECT)
                        != PackageManager.PERMISSION_GRANTED) {
                    return;
                    }
                    Log.d(TAG, "device found: " + device.getName() + " - " + device.getAddress());


                    if (testPLUXDevice(device.getName(), device.getAddress())) {
                        Intent scanIntent = new Intent(Constants.ACTION_MESSAGE_SCAN);
                        scanIntent.putExtra(Constants.EXTRA_DEVICE_SCAN, device);
                        scanIntent.putExtra(Constants.EXTRA_DEVICE_RSSI, rssi);
                        activityContext.sendBroadcast(scanIntent);
                    }
                }
            }
        };
        activityContext.registerReceiver(mReceiver, filter);
    }

    public void closeScanReceiver() {
        activityContext.unregisterReceiver(mReceiver);
    }


    public void getPairedDevices() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activityContext.checkSelfPermission(
            Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Missing BLUETOOTH_CONNECT permission");
            return;
        }

        // Get a set of currently paired devices
        Set<BluetoothDevice> pairedDevices = mBtAdapter.getBondedDevices();

        // If there are paired devices, add each one to the ArrayAdapter
        if (pairedDevices.size() > 0) {
            for (BluetoothDevice device : pairedDevices) {
                if (testPLUXDevice(device.getName(), device.getAddress())) {
                    Intent scanIntent = new Intent(Constants.ACTION_MESSAGE_SCAN);
                    scanIntent.putExtra(Constants.EXTRA_DEVICE_SCAN, device);
                    activityContext.sendBroadcast(scanIntent);

                    Log.d(TAG, "device found: " + device.getName());
                }
            }
        }
    }


    public void stopScan() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activityContext.checkSelfPermission(
            Manifest.permission.BLUETOOTH_SCAN)
            != PackageManager.PERMISSION_GRANTED) {

            Log.e(TAG, "Missing BLUETOOTH_SCAN permission");
            return;
        }

        // Make sure we're not doing discovery anymore
        if (mBtAdapter != null) {
            mBtAdapter.cancelDiscovery();
        }
    }

    public void doDiscovery() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            activityContext.checkSelfPermission(
                Manifest.permission.BLUETOOTH_SCAN)
                != PackageManager.PERMISSION_GRANTED) {
        Log.e(TAG, "Missing BLUETOOTH_SCAN permission");
        return;
    }

    if (mBtAdapter.isDiscovering()) {
        mBtAdapter.cancelDiscovery();
    }

    if (!mBtAdapter.startDiscovery()) {
        Log.e(TAG, "Bluetooth discovery failed");
    }
}

    public static boolean testPLUXDevice(String name, String address) {
        if (name != null) {
            if (name.toLowerCase().contains("bitalino")) {
                return true;
            }
        }
        else{
            if (address.contains("20:15:12:")){
                return true;
            }
        }
        return false;
    }


}