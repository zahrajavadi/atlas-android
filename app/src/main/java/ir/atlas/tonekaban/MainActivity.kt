package ir.atlas.tonekaban

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.JavascriptInterface
import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.graphics.Color
import android.view.Gravity
import android.view.WindowManager
import android.content.Intent

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private lateinit var offlineNotice: TextView
    private val enhancementHandler = Handler(Looper.getMainLooper())
    private val homeUrl = "https://zahrajavadi.github.io/-_-/"

    private val enhancementScript = """
(function(){
  try {
    var old=document.getElementById('atlas-android-enhancements');
    if(old) old.remove();
    var host=document.createElement('div');
    host.id='atlas-android-enhancements';
    host.style.cssText='font-family:Tahoma,Arial,sans-serif;direction:rtl;margin:10px 0;color:#153b35';
    var dateBox=document.createElement('div');
    dateBox.style.cssText='background:linear-gradient(120deg,#153b35,#247b69);color:white;border-radius:16px;padding:13px 16px;margin:8px 0 14px;box-shadow:0 5px 16px #153b3525;font-size:15px;font-weight:bold;text-align:center';
    var now=new Date();
    var weekday=new Intl.DateTimeFormat('fa-IR',{weekday:'long',timeZone:'Asia/Tehran'}).format(now);
    var date=new Intl.DateTimeFormat('fa-IR-u-ca-persian-nu-arabext',{year:'numeric',month:'2-digit',day:'2-digit',timeZone:'Asia/Tehran'}).format(now);
    dateBox.textContent='امروز، '+weekday+'  '+date;
    host.appendChild(dateBox);
    var admin=document.getElementById('adminView');
    if(admin && !admin.classList.contains('hidden') && !document.getElementById('atlas-daily-progress')){
      var chart=document.createElement('section');
      chart.id='atlas-daily-progress';
      chart.style.cssText='background:#fff;border:1px solid #dce9e5;border-radius:18px;padding:14px;margin:12px 0 18px;box-shadow:0 6px 20px #173f3510';
      chart.innerHTML='<div style="display:flex;align-items:center;justify-content:space-between;gap:8px;flex-wrap:wrap"><div><div style="font-size:17px;font-weight:800;color:#153b35">نمودار پیشرفت روزانه</div><div style="font-size:12px;color:#71827c;margin-top:4px">مقایسه روند ثبت گزارش مدارس و حضور</div></div><button id="atlas-chart-refresh" type="button" style="border:0;border-radius:10px;background:#e6f3ef;color:#176b58;padding:9px 13px;font-weight:bold">بروزرسانی نمودار</button></div><div style="display:flex;align-items:center;gap:8px;margin:12px 0;color:#52655e;font-size:12px">تعداد کل مدارس مبنا: <input id="atlas-school-target" type="number" min="1" max="500" value="90" style="width:65px;padding:7px;border:1px solid #cbd9d4;border-radius:8px"> <span>مدرسه</span></div><div id="atlas-chart-status" style="font-size:12px;color:#71827c;padding:8px 0">در حال دریافت سوابق…</div><div id="atlas-chart-content"></div>';
      var summary=document.getElementById('summaryCards');
      if(summary && summary.parentNode) summary.parentNode.insertBefore(chart,summary);
      else admin.insertBefore(chart,admin.firstChild);
      var refreshChart=function(){
        var status=document.getElementById('atlas-chart-status');
        var content=document.getElementById('atlas-chart-content');
        if(!status||!content)return;
        status.textContent='در حال دریافت سوابق گزارش‌ها…';
        content.innerHTML='';
        var token=null;
        for(var i=0;i<localStorage.length;i++){
          var key=localStorage.key(i);
          if(key && key.indexOf('auth-token')>=0){
            try { var item=JSON.parse(localStorage.getItem(key)||'{}'); if(item.access_token){token=item.access_token;break;} } catch(e){}
          }
        }
        if(!token){status.textContent='برای نمایش نمودار ابتدا وارد پنل مرکزی شوید.';return;}
        fetch('https://ptumidxcxtsqlsfdrsig.supabase.co/functions/v1/atlas-api',{
          method:'POST',
          headers:{'Content-Type':'application/json','apikey':'sb_publishable_zUOCbkflXPYhdy31d0WueQ__45flyUa','Authorization':'Bearer '+token},
          body:JSON.stringify({action:'reports'})
        }).then(function(res){return res.json().then(function(data){if(!res.ok)throw new Error(data.error||'خطا در دریافت اطلاعات');return data;});})
        .then(function(data){
          var rows=data.reports||[];
          var grouped={};
          rows.forEach(function(r){
            var day=String(r.report_date||'').slice(0,10);
            if(!day)return;
            if(!grouped[day])grouped[day]={schools:{},studentSum:0,studentN:0,teacherTotal:0,teacherPresent:0};
            var g=grouped[day],school=String(r.school_name||'').trim().toLocaleLowerCase('fa');
            if(school)g.schools[school]=true;
            var pct=r.student_attendance_percentage;
            if(pct!==null && pct!==undefined && pct!=='' && isFinite(Number(pct))){g.studentSum+=Number(pct);g.studentN++;}
            g.teacherTotal+=Number(r.teachers_total)||0;
            g.teacherPresent+=Number(r.teachers_present)||0;
          });
          var targetInput=document.getElementById('atlas-school-target');
          var target=Math.max(1,Number(targetInput&&targetInput.value)||90);
          var todayParts=new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Tehran',year:'numeric',month:'2-digit',day:'2-digit'}).formatToParts(new Date());
          var todayObj={};todayParts.forEach(function(p){todayObj[p.type]=p.value;});
          var cursor=new Date(Date.UTC(Number(todayObj.year),Number(todayObj.month)-1,Number(todayObj.day)));
          var days=[];
          for(var n=13;n>=0;n--){var d=new Date(cursor.getTime()-n*86400000);var iso=d.getUTCFullYear()+'-'+String(d.getUTCMonth()+1).padStart(2,'0')+'-'+String(d.getUTCDate()).padStart(2,'0');days.push(iso);}
          var fmt=new Intl.DateTimeFormat('fa-IR-u-ca-persian-nu-arabext',{month:'2-digit',day:'2-digit',timeZone:'UTC'});
          var html='<div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:8px;margin:8px 0 12px">';
          var latest=days.slice().reverse().find(function(d){return grouped[d]&&Object.keys(grouped[d].schools).length;});
          var latestData=latest?grouped[latest]:null;
          var latestCount=latestData?Object.keys(latestData.schools).length:0;
          var student=latestData&&latestData.studentN?Math.round(latestData.studentSum/latestData.studentN):null;
          var teacher=latestData&&latestData.teacherTotal?Math.round(latestData.teacherPresent/latestData.teacherTotal*100):null;
          html+='<div style="background:#edf7f3;border-radius:12px;padding:10px"><div style="font-size:11px;color:#62756e">مدارس گزارش‌دهنده، آخرین روز دارای گزارش</div><b style="font-size:23px;color:#176b58">'+latestCount.toLocaleString('fa-IR')+'</b></div>';
          html+='<div style="background:#edf7f3;border-radius:12px;padding:10px"><div style="font-size:11px;color:#62756e">مدارس باقی‌مانده تا سقف '+target.toLocaleString('fa-IR')+'</div><b style="font-size:23px;color:#176b58">'+Math.max(0,target-latestCount).toLocaleString('fa-IR')+'</b></div>';
          html+='<div style="background:#f2f5fb;border-radius:12px;padding:10px"><div style="font-size:11px;color:#62756e">میانگین حضور دانش‌آموزان</div><b style="font-size:22px;color:#355b94">'+(student===null?'—':student.toLocaleString('fa-IR')+'٪')+'</b></div>';
          html+='<div style="background:#f2f5fb;border-radius:12px;padding:10px"><div style="font-size:11px;color:#62756e">درصد حضور دبیران</div><b style="font-size:22px;color:#355b94">'+(teacher===null?'—':teacher.toLocaleString('fa-IR')+'٪')+'</b></div></div>';
          html+='<div style="font-weight:bold;font-size:13px;margin:12px 0 8px">روند ۱۴ روز اخیر</div>';
          days.forEach(function(day){
            var g=grouped[day],count=g?Object.keys(g.schools).length:0;
            var label=fmt.format(new Date(day+'T12:00:00Z'));
            html+='<div style="padding:9px 0;border-bottom:1px solid #edf1ef">';
            html+='<div style="display:flex;justify-content:space-between;gap:8px;font-size:12px;margin-bottom:6px"><b>'+label+'</b><span style="color:'+(g?'#176b58':'#9a6b38')+'">'+(g?count.toLocaleString('fa-IR')+' مدرسه گزارش‌دهنده':'داده ثبت نشده')+'</span></div>';
            if(g){var width=Math.min(100,count/target*100);html+='<div style="height:9px;background:#edf2f0;border-radius:20px;overflow:hidden"><div style="height:100%;width:'+width+'%;background:linear-gradient(90deg,#2c9b7d,#176b58);border-radius:20px"></div></div><div style="display:flex;justify-content:space-between;font-size:10px;color:#71827c;margin-top:5px"><span>حضور دانش‌آموز: '+(g.studentN?Math.round(g.studentSum/g.studentN).toLocaleString('fa-IR')+'٪':'ثبت نشده')+'</span><span>حضور دبیر: '+(g.teacherTotal?Math.round(g.teacherPresent/g.teacherTotal*100).toLocaleString('fa-IR')+'٪':'ثبت نشده')+'</span></div>';}
            else html+='<div style="height:9px;border:1px dashed #d7dfdb;border-radius:20px;background:#fafbfa"></div>';
            html+='</div>';
          });
          content.innerHTML=html;
          status.textContent='سوابق دریافتی: '+rows.length.toLocaleString('fa-IR')+' گزارش؛ روزهای بدون گزارش با عنوان «داده ثبت نشده» مشخص شده‌اند.';
        }).catch(function(err){status.textContent='دریافت نمودار ناموفق بود: '+(err.message||'خطای ارتباط');});
      };
      document.getElementById('atlas-chart-refresh').onclick=refreshChart;
      document.getElementById('atlas-school-target').onchange=refreshChart;
      refreshChart();
    }
    var body=document.body;
    if(body && !document.getElementById('atlas-today-date')){host.id='atlas-today-date';body.insertBefore(host,body.firstChild);}
  } catch(e) {}
})();
""".trimIndent()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(16, 47, 43)
        window.navigationBarColor = Color.rgb(16, 47, 43)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.rgb(246, 250, 249))
        webView = WebView(this)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(15, 118, 110))
        }
        offlineNotice = TextView(this).apply {
            text = "اتصال اینترنت برقرار نیست؛ محتوای ذخیره‌شده ممکن است نمایش داده شود"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(153, 87, 28))
            gravity = Gravity.CENTER
            textSize = 12f
            visibility = View.GONE
            setPadding(12, 12, 12, 12)
        }
        root.addView(webView, FrameLayout.LayoutParams(-1, -1))
        root.addView(progress, FrameLayout.LayoutParams(-1, 5, Gravity.TOP))
        root.addView(offlineNotice, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        setContentView(root)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        webView.addJavascriptInterface(AtlasDownloadBridge(), "AtlasDownloadBridge")
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            loadsImagesAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = userAgentString + " AtlasTonekaban/1.1"
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                return if (uri.host == "zahrajavadi.github.io") false else {
                    try { startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Exception) { }
                    true
                }
            }
            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                if (request?.isForMainFrame == true) offlineNotice.visibility = View.VISIBLE
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                offlineNotice.visibility = View.GONE
                webView.evaluateJavascript(enhancementScript, null)
                var attempts = 0
                val retry = object : Runnable {
                    override fun run() {
                        if (isFinishing || isDestroyed || attempts >= 180) return
                        webView.evaluateJavascript(enhancementScript, null)
                        attempts++
                        enhancementHandler.postDelayed(this, 2000)
                    }
                }
                enhancementHandler.postDelayed(retry, 2000)
            }
        }
        if (savedInstanceState != null) webView.restoreState(savedInstanceState)
        else webView.loadUrl(homeUrl)
    }

    private inner class AtlasDownloadBridge {
        @JavascriptInterface
        fun saveBase64(base64: String, filename: String, mimeType: String): String {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                return "ERROR: ذخیره مستقیم در پوشه Downloads به اندروید ۱۰ یا بالاتر نیاز دارد."
            }
            return try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, filename)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return "ERROR: ساخت فایل در پوشه Downloads ناموفق بود."
                try {
                    val bytes = Base64.decode(base64, Base64.DEFAULT)
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: throw IllegalStateException("امکان نوشتن فایل وجود ندارد.")
                    val ready = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    resolver.update(uri, ready, null, null)
                    "OK"
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    throw e
                }
            } catch (e: Exception) {
                "ERROR: " + (e.message ?: "ذخیره فایل ناموفق بود.")
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    override fun onDestroy() {
        enhancementHandler.removeCallbacksAndMessages(null)
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
