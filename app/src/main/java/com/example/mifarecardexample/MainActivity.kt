package com.example.mifarecardexample

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.mifarecardexample.databinding.ActivityMainBinding
import com.horizonpay.smartpossdk.SdkResult
import com.horizonpay.smartpossdk.aidl.cardreader.IAidlCardReader
import com.horizonpay.smartpossdk.aidl.emv.AidlCheckCardListener
import com.horizonpay.smartpossdk.aidl.m0ccard.IAidlM0CCard
import com.horizonpay.smartpossdk.aidl.m0ev1card.IAidlM0Ev1Card
import com.horizonpay.smartpossdk.aidl.m1card.IAidlM1Card
import com.horizonpay.smartpossdk.aidl.magcard.TrackData
import com.horizonpay.smartpossdk.data.CardReaderConst
import com.horizonpay.smartpossdk.data.CardTypeConst
import com.horizonpay.smartpossdk.data.MifareConst
import com.horizonpay.utils.AlgorithmUtils
import com.horizonpay.utils.ConvertUtils
import java.util.Arrays

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private lateinit var cardReader: IAidlCardReader
    private lateinit var m1Card: IAidlM1Card
    private lateinit var m0Ev1Card: IAidlM0Ev1Card
    private lateinit var m0CCard: IAidlM0CCard

    private var supportsM1 = false

    private var alertDialogBuilder: AlertDialog? = null
    private lateinit var searchCardDialog: SearchCardFragment

    private var cardUid = ""

    companion object {
        const val TAG = "MainActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        Handler(Looper.getMainLooper()).postDelayed({
            setupReaders()
        }, 1000)

        binding.button.setOnClickListener {
            showSearchCardDialog()
            searchCard(
                arrayOf(
                    CardReaderConst.ReaderTYPE.ICC_READERTYPE_M1CARD,
                    CardReaderConst.ReaderTYPE.ICC_READERTYPE_M0CCARD,
                    CardReaderConst.ReaderTYPE.ICC_READERTYPE_M0Ev1CARD
                )
            )
        }
    }

    private fun setupReaders() {
        cardReader = DeviceHelper.getCardReader()
        m1Card = DeviceHelper.getM1CardHandler()
        m0CCard = DeviceHelper.getM0CCardHandler()
        m0Ev1Card = DeviceHelper.getM0Ev1CardHandler()
        supportsM1 = m1Card.isSupport
    }

    private fun showSearchCardDialog() {
        searchCardDialog = SearchCardFragment()
        searchCardDialog.show(supportFragmentManager, "SearchCardFragment")
    }

    private fun dismissSearchCardDialog() {
        searchCardDialog.dismiss()
    }

    private fun showAlertDialog(title: String, message: String) {
        if (searchCardDialog.isVisible) {
            dismissSearchCardDialog()
        }
        alertDialogBuilder = AlertDialog.Builder(this).apply {
            setTitle(title)
            setMessage(message)
            setCancelable(false)
            setPositiveButton("Close") { _, _ ->
                dismissAlertDialog()
            }
        }.create()
        runOnUiThread {
            alertDialogBuilder?.show()
        }
    }

    private fun dismissAlertDialog() {
        alertDialogBuilder?.dismiss()
        alertDialogBuilder = null
    }

    private fun searchCard(cardType: Array<String>) {
        try {
            cardReader.readICCard(false, true, 30 * 1000, cardType, checkCardListener)
        } catch (e: RemoteException) {
            e.printStackTrace()
        }
    }

    private val checkCardListener: AidlCheckCardListener.Stub = object : AidlCheckCardListener.Stub() {
        @Throws(RemoteException::class)
        override fun onFindMagCard(data: TrackData) {
            Log.i(TAG, "onFindMagCard: ")
        }

        @Throws(RemoteException::class)
        override fun onSwipeCardFail() {
            Log.i(TAG, "onSwipeCardFail: ")
        }

        @Throws(RemoteException::class)
        override fun onFindICCard() {
            Log.i(TAG, "Find Contact IC Card")
        }

        @Throws(RemoteException::class)
        override fun onFindRFCard(ctlsCardType: Int) {
            Log.i(TAG, "onFindRFCard: Find Contactless IC Card of type: $ctlsCardType")
            mifareCardProcess(ctlsCardType)
        }

        @Throws(RemoteException::class)
        override fun onTimeout() {
            Log.i(TAG, "onTimeout")
            showAlertDialog("Timeout", "Could not find or read tapped card.")
        }

        @Throws(RemoteException::class)
        override fun onCancelled() {
            showAlertDialog("Cancelled", "Search card cancelled.")
        }

        @Throws(RemoteException::class)
        override fun onError(errCode: Int) {
            showAlertDialog("Error", "Error occurred while searching for card.")
            Log.e(TAG, "onError: $errCode")
        }
    }


    private fun mifareCardProcess(cardType: Int) {
        Log.i(TAG, "cardType is $cardType")
        dismissSearchCardDialog()
        when (cardType) {
            CardTypeConst.MIFARE_TYPE.MIFARE_CLASSIC_CARD -> m1CardProcess()
            CardTypeConst.MIFARE_TYPE.MIFARE_ULTRALIGHT_EV1 -> m0Ev1CardProcess()
            CardTypeConst.MIFARE_TYPE.MIFARE_ULTRALIGHT_C -> m0CCardProcess()
        }
    }

    private fun m0Ev1CardProcess() {
        val builder = StringBuilder()
        try {
            builder.append("Mifare Ultralight EV1 Card Test\n")

            val ver = ByteArray(16)
            m0Ev1Card.getVersion(ConvertUtils.hexString2Bytes("03000000"), ver)
            builder.append("Version:" + ConvertUtils.bytes2HexString(ver) + "\n")

            val sign = ByteArray(40)
            m0Ev1Card.readSign(ConvertUtils.hexString2Bytes("0B000000"), sign)
            builder.append("ReadSign:" + ConvertUtils.bytes2HexString(sign) + "\n")

            val bytes = ByteArray(4)
            val readResult = ByteArray(24)
            for (i in 0..39) {
                HexUtil.int2bytes(i, bytes, 0)
                m0Ev1Card.read(
                    ConvertUtils.hexString2Bytes("04000000" + ConvertUtils.bytes2HexString(bytes)),
                    readResult
                )
                val outPut = ("""---------
page $i  page byte ${ConvertUtils.bytes2HexString(bytes)} ${ConvertUtils.bytes2HexString(readResult)}
""")
                builder.append(outPut + "\n")
                Log.i("M0ev1-read", outPut)
            }
            cardReadSuccessfully()
        } catch (e: RemoteException) {
            e.printStackTrace()
        }
    }


    private fun m0CCardProcess() {
        val cmdRead = "04000000"
        val builder = StringBuilder()

        val result = ByteArray(24)
        try {
            builder.append("Mifare Ultralight C Card Test\n")
            m0CCard.read(ConvertUtils.hexString2Bytes(cmdRead + "01000000"), result)
            builder.append("read:" + ConvertUtils.bytes2HexString(result) + "\n")

            for (i in 0..20) {
                val pageIdx = ByteArray(4)
                val rst2 = ByteArray(24)
                HexUtil.int2bytes(i, pageIdx, 0)
                m0CCard.read(ConvertUtils.hexString2Bytes(cmdRead + ConvertUtils.bytes2HexString(pageIdx)), rst2)

                val outPut = ("""---------
page $i  page byte ${ConvertUtils.bytes2HexString(pageIdx)} ${ConvertUtils.bytes2HexString(rst2)}
""")
                builder.append(outPut)
                Log.i("M0c-read", outPut)
            }

            //auth1auth2
            val keyDouble = ConvertUtils.hexString2Bytes("49454D4B41455242214E4143554F5946")
            val randomA = ConvertUtils.hexString2Bytes("A8AF3B256C75ED40")
            val auth1Cmd = "08000000"
            val auth2Cmd = "09000000"
            val auth1Out = ByteArray(16)

            m0CCard.auth1(ConvertUtils.hexString2Bytes(auth1Cmd), auth1Out)
            Log.i(TAG, "auth1out-" + ConvertUtils.bytes2HexString(auth1Out))
            builder.append("auth1 out: " + ConvertUtils.bytes2HexString(auth1Out) + "\n")
            val randomBEncrypt = ByteArray(8)
            System.arraycopy(auth1Out, 8, randomBEncrypt, 0, 8)
            val iv = ByteArray(8)
            System.arraycopy(randomBEncrypt, 0, iv, 0, 8)
            Log.i(TAG, ConvertUtils.bytes2HexString(randomBEncrypt)) //Get Random bytes after encryption
            builder.append("randomBEncrypt: " + ConvertUtils.bytes2HexString(randomBEncrypt) + "\n")

            val randomB = AlgorithmUtils.decrypt3DESCBC(randomBEncrypt, keyDouble, ByteArray(8))
            val randomBFirstB2Last: ByteArray = HexUtil.insertFirst2Last(randomB) //第一个字节放到最后一个

            val randomARandomBFirst2Last =
                ConvertUtils.bytes2HexString(randomA) + ConvertUtils.bytes2HexString(randomBFirstB2Last)

            Log.i(TAG, "rbEncrypt-" + ConvertUtils.bytes2HexString(randomBEncrypt))
            Log.i(TAG, "rb-" + ConvertUtils.bytes2HexString(randomB))
            Log.i(TAG, "rbf2l-" + ConvertUtils.bytes2HexString(randomBFirstB2Last))
            Log.i(TAG, "ra+rbf2l-$randomARandomBFirst2Last")
            Log.i(TAG, "IV-" + ConvertUtils.bytes2HexString(iv))

            builder.append("rbEncrypt-" + ConvertUtils.bytes2HexString(randomBEncrypt) + "\n")
            builder.append("rb-" + ConvertUtils.bytes2HexString(randomB) + "\n")
            builder.append("rbf2l-" + ConvertUtils.bytes2HexString(randomBFirstB2Last) + "\n")
            builder.append("ra+rbf2l-$randomARandomBFirst2Last\n")
            builder.append("IV-" + ConvertUtils.bytes2HexString(iv) + "\n")

            val asAuth2Input = AlgorithmUtils.encrypt3DESCBC(
                ConvertUtils.hexString2Bytes(randomARandomBFirst2Last),
                keyDouble,
                iv
            )

            val asAuth2InputStr = ConvertUtils.bytes2HexString(asAuth2Input)
            val ivCard = ByteArray(8)
            System.arraycopy(asAuth2Input, 8, ivCard, 0, 8)

            builder.append("asAuth2InputStr-$asAuth2InputStr\n")
            val auth2 = ConvertUtils.hexString2Bytes(auth2Cmd + asAuth2InputStr)
            val auth2Out = ByteArray(16)
            m0CCard.auth2(auth2, auth2Out)

            val auth2Out8 = ByteArray(8)
            System.arraycopy(auth2Out, 8, auth2Out8, 0, 8)

            val randomAF2L = AlgorithmUtils.decrypt3DESCBC(auth2Out8, keyDouble, ivCard)

            val randomAOriginal: ByteArray = HexUtil.insertLast2First(randomAF2L)

            builder.append("auth2-" + ConvertUtils.bytes2HexString(auth2) + "\n")
            builder.append("auth2Out-" + ConvertUtils.bytes2HexString(auth2Out) + "\n")
            builder.append("auth2Out8-" + ConvertUtils.bytes2HexString(auth2Out8) + "\n")
            builder.append("IVCard-" + ConvertUtils.bytes2HexString(ivCard) + "\n")
            builder.append("randomAF2L-" + ConvertUtils.bytes2HexString(randomAF2L) + "\n")
            builder.append("randomAOriginal-" + ConvertUtils.bytes2HexString(randomAOriginal) + "\n")
            if (ConvertUtils.bytes2HexString(randomA) == ConvertUtils.bytes2HexString(randomAOriginal)) {
                builder.append("auth1-auth2-success" + "\n")
            } else {
                builder.append("auth1-auth2-failed" + "\n")
            }

            cardReadSuccessfully()
        } catch (e: RemoteException) {
            e.printStackTrace()
        }
    }


    private fun m1CardProcess() {
        try {
            val key = byteArrayOf(
                0xff.toByte(),
                0xff.toByte(),
                0xff.toByte(),
                0xff.toByte(),
                0xff.toByte(),
                0xff.toByte()
            )
            val uid = ByteArray(64)

            val builder = StringBuilder()

            val ret: Int = m1Card.authority(MifareConst.KeyType.KEYTYPE_A, 1, key, uid)
            if (ret != SdkResult.Success) {
                showAlertDialog("Error", "M1 card authority:$ret")
                return
            }

            val paddedUid = ConvertUtils.bytes2HexString(uid)
            cardUid = paddedUid.substring(0, 8)
            Log.d(TAG, "m1CardProcess: $paddedUid")

            Log.i(TAG, "CARD UID: $cardUid")

            val len = 16
            val buf = ByteArray(len)
            val value = byteArrayOf(0x0A.toByte())
            val write = byteArrayOf(
                0x12.toByte(),
                0x34.toByte(),
                0x56.toByte(),
                0x78.toByte(),
                0x90.toByte(),
                0xAB.toByte(),
                0xCD.toByte(),
                0xEF.toByte(),
                0x12.toByte(),
                0x34.toByte(),
                0x56.toByte(),
                0x78.toByte(),
                0x90.toByte(),
                0xAB.toByte(),
                0xCD.toByte(),
                0xEF.toByte()
            )

            val write1 = byteArrayOf(
                0x12.toByte(),
                0x34.toByte(),
                0x56.toByte(),
                0x78.toByte(),
                0x90.toByte(),
                0xAB.toByte(),
                0xCD.toByte(),
                0xEF.toByte(),
                0x12.toByte(),
                0x34.toByte(),
                0x56.toByte(),
                0x78.toByte(),
                0x90.toByte(),
                0xAB.toByte(),
                0xCD.toByte(),
                0xEF.toByte()
            )

            Arrays.fill(write, 0x00.toByte())

            write[4] = 0xff.toByte()
            write[5] = 0xff.toByte()
            write[6] = 0xff.toByte()
            write[7] = 0xff.toByte()
            write[12] = 0
            write[13] = 0
            write[14] = 0
            write[15] = 0

            builder.append("M1Card Test\n")
            m1Card.readBlock(4, buf)
            builder.append("readBlock4:" + HexUtil.bytesToHexString(buf) + "\n")

            val result: Int = m1Card.writeBlock(4, write1)
            builder.append(
                """writeBlock4:${HexUtil.bytesToHexString(write1)}
                    result: $result
                """
            )

            m1Card.readBlock(4, buf)
            builder.append("readBlock4:" + HexUtil.bytesToHexString(buf) + "\n")

            m1Card.readBlock(0, buf)
            builder.append("readBlock0:" + HexUtil.bytesToHexString(buf) + "\n")

            m1Card.readBlock(1, buf)
            builder.append("readBlock1:" + HexUtil.bytesToHexString(buf) + "\n")

            m1Card.operateBlock(MifareConst.OperType.INCREMENT, 4, value, 0)
            m1Card.readBlock(4, buf)
            builder.append("=====operateBlock INCREMENT=====\n")
            builder.append("readBlock4:" + HexUtil.bytesToHexString(buf) + "\n")

            m1Card.operateBlock(MifareConst.OperType.DECREMENT, 4, value, 0)
            m1Card.readBlock(4, buf)
            builder.append("=====operateBlock DECREMENT=====\n")
            builder.append("readBlock4:" + HexUtil.bytesToHexString(buf) + "\n")

            m1Card.operateBlock(MifareConst.OperType.BACKUP, 4, null, 1)
            m1Card.readBlock(4, buf)
            builder.append("=====operateBlock BACKUP=====\n")
            builder.append("readBlock4:" + HexUtil.bytesToHexString(buf) + "\n")

            cardReadSuccessfully()

            Log.i(TAG, builder.toString())

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun cardReadSuccessfully() {
        val intent = Intent(this, SuccessActivity::class.java)
        intent.putExtra("cardUid", cardUid)
        startActivity(intent)
    }
}