package com.example.plateocr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.TextRecognition
import java.io.File

class MainActivity : AppCompatActivity() {

    // 조회 사이트 주소는 여기만 바꾸면 됩니다.
    private val siteUrl = "https://www.ev.or.kr"

    private val recognizer by lazy {
        TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    }

    private lateinit var preview: ImageView
    private lateinit var status: TextView
    private lateinit var etPlate: EditText
    private var photoFile: File? = null
    private var photoUri: Uri? = null

    // 번호판 패턴: 숫자 2~3자리 + 한글 1자 + 숫자 4자리
    private val plateRegex = Regex("\\d{2,3}[가-힣]\\d{4}")

    private val takePicture =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok) recognize() else status.text = "촬영이 취소되었습니다."
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        preview = findViewById(R.id.preview)
        status = findViewById(R.id.status)
        etPlate = findViewById(R.id.etPlate)

        findViewById<Button>(R.id.btnCapture).setOnClickListener { capture() }

        findViewById<Button>(R.id.btnCopy).setOnClickListener {
            val text = etPlate.text.toString().trim()
            if (text.isEmpty()) {
                Toast.makeText(this, "복사할 번호가 없습니다.", Toast.LENGTH_SHORT).show()
            } else {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("plate", text))
                Toast.makeText(this, "복사됨: $text", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnSite).setOnClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(siteUrl)))
        }
    }

    private fun capture() {
        val dir = File(cacheDir, "photos").apply { mkdirs() }
        val file = File(dir, "plate.jpg")
        photoFile = file
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        photoUri = uri
        takePicture.launch(uri)
    }

    private fun recognize() {
        val file = photoFile ?: return
        val uri = photoUri ?: return
        status.text = "인식 중..."
        preview.setImageBitmap(BitmapFactory.decodeFile(file.absolutePath))

        val image = InputImage.fromFilePath(this, uri)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val plate = extractPlate(result.text)
                if (plate != null) {
                    etPlate.setText(plate)
                    status.text = "인식 완료. 틀리면 직접 수정하세요."
                } else {
                    etPlate.setText("")
                    status.text = "번호를 찾지 못했습니다. 다시 촬영하거나 직접 입력하세요.\n(인식 원문: ${result.text.replace("\n", " ")})"
                }
                file.delete() // 사진 저장 안 함
            }
            .addOnFailureListener {
                status.text = "인식 실패: ${it.message}"
                file.delete()
            }
    }

    private fun extractPlate(raw: String): String? {
        val cleaned = raw
            .replace("\\s".toRegex(), "")
            .replace('O', '0').replace('o', '0').replace('D', '0')
            .replace('I', '1').replace('l', '1').replace('|', '1')
            .replace('B', '8').replace('S', '5')
        return plateRegex.find(cleaned)?.value
    }

    override fun onDestroy() {
        super.onDestroy()
        photoFile?.delete()
    }
}
