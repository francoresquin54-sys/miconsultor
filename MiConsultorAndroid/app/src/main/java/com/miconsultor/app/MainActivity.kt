package com.miconsultor.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : AppCompatActivity() {
    private lateinit var db: ProductDb
    private lateinit var root: LinearLayout
    private var cameraProvider: ProcessCameraProvider? = null
    private var cameraExecutor: ExecutorService? = null
    private var scannerActive = false
    private var previewView: PreviewView? = null
    private var analyzer: ImageAnalysis? = null
    private val handled = AtomicBoolean(false)
    private val green = Color.rgb(23,107,85)
    private val ink = Color.rgb(24,42,37)
    private val muted = Color.rgb(111,129,120)
    private val white = Color.WHITE
    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showScanner() else message("Necesitás habilitar el permiso de cámara para escanear.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = ProductDb(this)
        cameraExecutor = Executors.newSingleThreadExecutor()
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(247,250,248)) }
        setContentView(root)
        showHome()
    }

    private fun base(title: String, subtitle: String? = null) {
        stopCamera()
        root.removeAllViews()
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(20,18,20,18); setBackgroundColor(white)
        }
        val mark = TextView(this).apply {
            text = "M"; textSize = 22f; setTextColor(white); gravity = Gravity.CENTER
            setBackgroundColor(green); setPadding(13,7,13,7)
        }
        header.addView(mark)
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12,0,0,0) }
        brand.addView(TextView(this).apply { text = "MiConsultor"; textSize = 18f; setTextColor(ink); setTypeface(null,1) })
        brand.addView(TextView(this).apply { text = "Precios simples, siempre a mano"; textSize = 11f; setTextColor(muted) })
        header.addView(brand)
        root.addView(header)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(20,20,20,24)
        }
        root.addView(body, LinearLayout.LayoutParams(-1,0,1f))
        if (title.isNotBlank()) {
            body.addView(TextView(this).apply { text=title; textSize=26f; setTextColor(ink); setTypeface(null,1); setPadding(0,5,0,4) })
            if (!subtitle.isNullOrBlank()) body.addView(TextView(this).apply { text=subtitle; textSize=13f; setTextColor(muted); setPadding(0,0,0,18) })
        }
        body.tag = "body"
    }

    private fun body(): LinearLayout = root.findViewWithTag("body")

    private fun showHome() {
        base("", null)
        val b = body()
        b.addView(TextView(this).apply { text="TU NEGOCIO, MÁS SIMPLE"; textSize=11f; setTextColor(green); setTypeface(null,1); setPadding(0,15,0,10) })
        b.addView(TextView(this).apply { text="¿Qué necesitás\nhacer hoy?"; textSize=32f; setTextColor(ink); setTypeface(null,1) })
        b.addView(TextView(this).apply { text="Consultá un precio o mantené tu lista actualizada."; textSize=14f; setTextColor(muted); setPadding(0,10,0,26) })
        actionButton(b, "▦   Escanear producto", "Leé un código de barras con la cámara") { requestCamera() }
        actionButton(b, "☷   Administrar productos y precios", "Agregá, editá, buscá o eliminá productos") { showProducts() }
        b.addView(TextView(this).apply {
            text="✓  Tus productos se guardan en este dispositivo. No necesitás internet."
            textSize=12f; setTextColor(green); setPadding(14,20,14,20)
        })
        b.addView(TextView(this).apply { text="${db.all().size} productos guardados"; textSize=13f; setTextColor(muted); setPadding(4,15,0,0) })
    }

    private fun actionButton(parent: LinearLayout, title: String, sub: String, action: () -> Unit) {
        val box = LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; setPadding(17,17,17,17); background = rounded(if (title.contains("Escanear")) green else white)
            isClickable=true; isFocusable=true; setOnClickListener { action() }
        }
        box.addView(TextView(this).apply { text=title; textSize=16f; setTextColor(if(title.contains("Escanear")) white else ink); setTypeface(null,1) })
        box.addView(TextView(this).apply { text=sub; textSize=12f; setTextColor(if(title.contains("Escanear")) Color.rgb(220,242,232) else muted); setPadding(0,6,0,0) })
        val lp=LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=13; parent.addView(box,lp)
    }

    private fun showProducts(query: String = "") {
        base("Productos", "Administrá los productos de tu negocio.")
        val b=body()
        button(b, "＋  Agregar producto", green) { editProduct(null) }
        val search=EditText(this).apply {
            hint="Buscar por nombre o código…"; textSize=14f; singleLine=true
            setPadding(13,8,13,8); background=rounded(white)
        }
        b.addView(search, LinearLayout.LayoutParams(-1,-2).apply { topMargin=12; bottomMargin=12 })
        val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val scroll=ScrollView(this); scroll.addView(list); b.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        fun refresh(q:String) {
            list.removeAllViews()
            val items=db.all(q)
            list.addView(TextView(this).apply { text="${items.size} productos"; textSize=11f; setTextColor(muted); setPadding(2,6,2,10) })
            if(items.isEmpty()) list.addView(TextView(this).apply { text=if(q.isBlank()) "Todavía no hay productos. Agregá el primero." else "No se encontraron productos."; textSize=14f; setTextColor(muted); setPadding(8,24,8,24) })
            items.forEach { p ->
                val row=LinearLayout(this).apply {
                    orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL
                    setPadding(12,13,8,13); background=rounded(white)
                }
                val info=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
                info.addView(TextView(this).apply { text=p.name; textSize=14f; setTextColor(ink); setTypeface(null,1) })
                info.addView(TextView(this).apply { text=if(p.barcode.isBlank()) "Sin código de barras" else p.barcode; textSize=11f; setTextColor(muted); setPadding(0,4,0,0) })
                row.addView(info,LinearLayout.LayoutParams(0,-2,1f))
                row.addView(TextView(this).apply { text=money(p.price); textSize=14f; setTextColor(green); setTypeface(null,1); setPadding(5,0,8,0) })
                row.addView(TextView(this).apply { text="✎"; textSize=20f; setTextColor(green); setPadding(8,4,8,4); setOnClickListener { editProduct(p) } })
                val lp=LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=8; list.addView(row,lp)
            }
        }
        refresh(query)
        search.setText(query)
        search.addTextChangedListener(SimpleTextWatcher { refresh(it) })
        val back=TextView(this).apply { text="‹  Volver al inicio"; textSize=13f; setTextColor(green); setPadding(0,12,0,5); setOnClickListener { showHome() } }
        b.addView(back)
    }

    private fun editProduct(product: Product?) {
        val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(22,8,22,0) }
        fun field(hintText:String, value:String="", numeric:Boolean=false): EditText {
            val e=EditText(this).apply { hint=hintText; setText(value); textSize=15f; singleLine=true; setPadding(4,10,4,10) }
            if(numeric) e.inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            layout.addView(e); return e
        }
        val name=field("Nombre del producto",product?.name.orEmpty())
        val code=field("Código de barras (opcional)",product?.barcode.orEmpty(),true)
        val price=field("Precio en pesos",product?.price?.toString().orEmpty(),true)
        val dialog=AlertDialog.Builder(this).setTitle(if(product==null) "Nuevo producto" else "Editar producto")
            .setView(layout).setNegativeButton("Cancelar",null)
            .setPositiveButton("Guardar",null)
        if(product!=null) dialog.setNeutralButton("Eliminar",null)
        val d=dialog.create()
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val n=name.text.toString().trim(); val c=code.text.toString().trim()
                val amount=price.text.toString().replace(",",".").toDoubleOrNull()
                when {
                    n.isBlank() -> message("Escribí el nombre del producto.")
                    amount==null || amount<0 -> message("Ingresá un precio válido.")
                    db.barcodeExists(c,product?.id) -> message("Ese código ya está registrado en otro producto.")
                    else -> { db.save(product?.id,n,c,amount); d.dismiss(); showProducts() }
                }
            }
            if(product!=null) d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                AlertDialog.Builder(this).setMessage("¿Eliminar ${product.name}?").setNegativeButton("Cancelar",null)
                    .setPositiveButton("Eliminar") { _,_-> db.delete(product.id); d.dismiss(); showProducts() }.show()
            }
        }
        d.show()
    }

    private fun requestCamera() {
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) showScanner()
        else cameraPermission.launch(Manifest.permission.CAMERA)
    }

    private fun showScanner() {
        base("Escanear producto","Apuntá la cámara al código de barras.")
        val b=body()
        val preview=PreviewView(this).apply { scaleType=PreviewView.ScaleType.FILL_CENTER }
        previewView=preview
        b.addView(preview,LinearLayout.LayoutParams(-1,0,1f).apply { bottomMargin=12 })
        b.addView(TextView(this).apply { text="Centrà el código en la cámara. Compatible con EAN-13, EAN-8, UPC y otros formatos."; textSize=12f; setTextColor(muted); setPadding(0,4,0,10) })
        button(b,"Ingresar código manualmente",green) { manualLookup() }
        val back=TextView(this).apply { text="‹  Volver al inicio"; textSize=13f; setTextColor(green); setPadding(0,15,0,5); setOnClickListener { showHome() } }
        b.addView(back)
        startCamera(preview)
    }

    private fun startCamera(previewView: PreviewView) {
        val future=ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val provider=future.get(); cameraProvider=provider
                val preview=Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                handled.set(false)
                val imageAnalysis=ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                analyzer=imageAnalysis
                val barcodeScanner=BarcodeScanning.getClient()
                imageAnalysis.setAnalyzer(cameraExecutor!!) { imageProxy ->
                    val media=imageProxy.image
                    if(media==null || handled.get()) { imageProxy.close(); return@setAnalyzer }
                    val image=InputImage.fromMediaImage(media,imageProxy.imageInfo.rotationDegrees)
                    barcodeScanner.process(image)
                        .addOnSuccessListener { codes ->
                            val code=codes.firstOrNull { it.rawValue?.isNotBlank()==true }?.rawValue
                            if(code!=null && handled.compareAndSet(false,true)) runOnUiThread {
                                stopCamera()
                                showLookupResult(code)
                            }
                        }.addOnCompleteListener { imageProxy.close() }
                }
                provider.unbindAll()
                provider.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,preview,imageAnalysis)
                scannerActive=true
            } catch(e:Exception) { message("No se pudo iniciar la cámara. Probá ingresar el código manualmente.") }
        },ContextCompat.getMainExecutor(this))
    }

    private fun stopCamera() {
        try { cameraProvider?.unbindAll() } catch (_:Exception) {}
        scannerActive=false
    }

    private fun manualLookup() {
        val input=EditText(this).apply { hint="Código de barras"; inputType=android.text.InputType.TYPE_CLASS_NUMBER; textSize=18f }
        AlertDialog.Builder(this).setTitle("Buscar código").setView(input)
            .setNegativeButton("Cancelar",null).setPositiveButton("Buscar") { _,_ ->
                val code=input.text.toString().trim()
                if(code.isNotBlank()) showLookupResult(code) else message("Ingresá un código.")
            }.show()
    }

    private fun showLookupResult(code:String) {
        val p=db.byBarcode(code)
        if(p!=null) {
            AlertDialog.Builder(this).setTitle(p.name).setMessage("Código: $code\nPrecio: ${money(p.price)}")
                .setPositiveButton("Editar") { _,_-> editProduct(p) }
                .setNegativeButton("Cerrar",null).show()
        } else {
            AlertDialog.Builder(this).setTitle("Producto no registrado")
                .setMessage("No encontramos el código $code. ¿Querés registrarlo?")
                .setNegativeButton("Ahora no",null)
                .setPositiveButton("Registrar") { _,_-> editNewWithCode(code) }
                .show()
        }
    }

    private fun editNewWithCode(code:String) {
        val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(22,8,22,0) }
        val name=EditText(this).apply { hint="Nombre del producto"; textSize=15f }; layout.addView(name)
        val price=EditText(this).apply { hint="Precio en pesos"; inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; textSize=15f }; layout.addView(price)
        AlertDialog.Builder(this).setTitle("Registrar producto").setView(layout)
            .setNegativeButton("Cancelar",null).setPositiveButton("Guardar") { _,_ ->
                val n=name.text.toString().trim(); val v=price.text.toString().replace(",",".").toDoubleOrNull()
                if(n.isBlank()||v==null||v<0) message("Completá nombre y precio válidos.")
                else { db.save(null,n,code,v); message("Producto guardado."); showHome() }
            }.show()
    }

    private fun button(parent:LinearLayout,text:String,color:Int,action:()->Unit) {
        val v=TextView(this).apply {
            this.text=text; textSize=14f; setTextColor(white); gravity=Gravity.CENTER
            setPadding(15,15,15,15); background=rounded(color); isClickable=true; setOnClickListener { action() }
        }
        parent.addView(v,LinearLayout.LayoutParams(-1,-2).apply { bottomMargin=10 })
    }
    private fun rounded(color:Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply { setColor(color); cornerRadius=22f }
    private fun money(value:Double):String = NumberFormat.getCurrencyInstance(Locale("es","AR")).format(value)
    private fun message(text:String) { Toast.makeText(this,text,Toast.LENGTH_LONG).show() }

    override fun onDestroy() {
        stopCamera()
        cameraExecutor?.shutdown()
        db.close()
        super.onDestroy()
    }
}

class SimpleTextWatcher(val changed:(String)->Unit): android.text.TextWatcher {
    override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
    override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) { changed(s?.toString().orEmpty()) }
    override fun afterTextChanged(s:android.text.Editable?) {}
}
