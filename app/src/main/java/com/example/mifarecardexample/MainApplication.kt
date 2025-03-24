package com.example.mifarecardexample

import android.app.Application
import android.os.IBinder.DeathRecipient
import android.os.RemoteException
import android.util.Log
import com.horizonpay.smartpossdk.PosAidlDeviceServiceUtil
import com.horizonpay.smartpossdk.PosAidlDeviceServiceUtil.DeviceServiceListen
import com.horizonpay.smartpossdk.aidl.IAidlDevice
import com.horizonpay.utils.BaseUtils

class MainApplication: Application() {

    private lateinit var appInstance: MainApplication

    var deviceEngine: IAidlDevice? = null

    override fun onCreate() {
        super.onCreate()
        appInstance = this
        BaseUtils.init(this)
        bindHorizonDeviceService()
    }

    fun getDevice(): IAidlDevice? {
        return deviceEngine
    }

    fun getInstance(): MainApplication = appInstance

    fun bindHorizonDeviceService() {
        PosAidlDeviceServiceUtil.connectDeviceService(this, object : DeviceServiceListen {
            override fun onConnected(device: IAidlDevice) {
                deviceEngine = device
                DeviceHelper.initDevices(getInstance())
                try {
                    deviceEngine!!.asBinder().linkToDeath(deathRecipient, 0)
                    Log.i("HorizonDevice", "Device connected successfully")
                } catch (e: RemoteException) {
                    e.printStackTrace()
                }
            }

            override fun error(errorcode: Int) {
                Log.e("HorizonDevice", "Bind service error: $errorcode")
            }

            override fun onDisconnected() {
                Log.e("HorizonDevice", "Bind service disconnected!")
            }

            override fun onUnCompatibleDevice() {
                Log.e("HorizonDevice", "Device is incompatible with the SDK.")
            }
        })
    }

    private val deathRecipient: DeathRecipient = object : DeathRecipient {
        override fun binderDied() {
            Log.d("HorizonDevice", "binderDied devicing")

            if (deviceEngine == null) {
                Log.d("HorizonDevice", "binderDied device is null")
                return
            }

            deviceEngine!!.asBinder().unlinkToDeath(this, 0)
            deviceEngine = null

            //reBind driver Service
            bindHorizonDeviceService()
        }
    }
}