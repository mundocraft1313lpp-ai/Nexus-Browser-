package br.com.nexus.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONArray;
import org.json.JSONObject;

/** Single-WebView browser: no polling, no background service and no remote ad-block feed. */
public final class MainActivity extends Activity {
    private static final int BG=0xff090c12, PANEL=0xff151b25, GREEN=0xff4ade80, TEXT=0xfff1f5f9, MUTED=0xffa8b6c7;
    private SharedPreferences prefs;
    private Set<String> blockedHosts = Collections.emptySet();
    private volatile boolean adBlock = true;
    private final AtomicInteger blockedCount = new AtomicInteger();
    private LinearLayout root;
    private FrameLayout content;
    private EditText address;
    private TextView shield, message;
    private ProgressBar progress;
    private Button back, forward, refresh;
    private WebView web;
    private boolean loading = false;
    private boolean mainError = false;
    private boolean closed = false;
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("nexus_browser", MODE_PRIVATE);
        adBlock = prefs.getBoolean("adblock", true);
        loadBlocklist();
        buildUi();
        createWeb();
        boolean restored = state != null && web.restoreState(state) != null;
        if (restored) { updateAddress(web.getUrl()); updateNavigation(); }
        else if (!openIntent(getIntent())) navigate(UrlPolicy.HOME);
    }
    private void loadBlocklist() {
        HashSet<String> set = new HashSet<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(getAssets().open("blocked_hosts.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) set.add(UrlPolicy.normalizeHost(line));
            }
        } catch (Exception e) { Toast.makeText(this,"Lista de bloqueio indisponível",Toast.LENGTH_LONG).show(); }
        blockedHosts = Collections.unmodifiableSet(set);
    }
    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView label(String value, int color, float sp) {
        TextView t = new TextView(this); t.setText(value); t.setTextColor(color); t.setTextSize(sp); return t;
    }
    private Button button(String glyph, String description, Runnable action) {
        Button b = new Button(this); b.setText(glyph); b.setTextColor(GREEN); b.setTextSize(16); b.setAllCaps(false);
        b.setContentDescription(description); b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setPadding(0,0,0,0); b.setBackground(rounded(PANEL,12)); b.setOnClickListener(v -> action.run()); return b;
    }
    private void buildUi() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG); root.setFocusableInTouchMode(true);
        LinearLayout brand = new LinearLayout(this); brand.setGravity(Gravity.CENTER_VERTICAL); brand.setPadding(dp(12),dp(8),dp(12),dp(4));
        TextView name=label("NEXUS", GREEN, 22); name.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        brand.addView(name); TextView type=label("  BROWSER / 1.0", MUTED, 11); brand.addView(type,new LinearLayout.LayoutParams(0,-2,1));
        shield=label("",GREEN,12); shield.setGravity(Gravity.END|Gravity.CENTER_VERTICAL); brand.addView(shield); shield.setOnClickListener(v -> toggleBlock());
        shield.setContentDescription("Ativar ou desativar bloqueador de anúncios"); root.addView(brand,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout bar=new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(8),dp(4),dp(8),dp(6));
        address=new EditText(this); address.setSingleLine(true); address.setTextSize(15); address.setTextColor(TEXT); address.setHintTextColor(MUTED);
        address.setHint("Pesquisar no Google ou digitar URL"); address.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI); address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setSelectAllOnFocus(true); address.setPadding(dp(12),0,dp(8),0); address.setBackground(rounded(PANEL,12));
        address.setOnEditorActionListener((v,id,event)-> { if(id==EditorInfo.IME_ACTION_GO || (event!=null&&event.getKeyCode()==android.view.KeyEvent.KEYCODE_ENTER&&event.getAction()==android.view.KeyEvent.ACTION_DOWN)){ submit(); return true; } return false; });
        bar.addView(address,new LinearLayout.LayoutParams(0,dp(48),1));
        Button go=button("Ir","Pesquisar ou acessar endereço",this::submit); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(48),dp(48)); p.leftMargin=dp(5); bar.addView(go,p); root.addView(bar);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal); progress.setMax(100); progress.setVisibility(View.INVISIBLE); root.addView(progress,new LinearLayout.LayoutParams(-1,dp(3)));
        message=label("",MUTED,12); message.setPadding(dp(10),dp(4),dp(10),dp(4)); message.setVisibility(View.GONE); root.addView(message);
        content=new FrameLayout(this); root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout controls=new LinearLayout(this); controls.setGravity(Gravity.CENTER_VERTICAL); controls.setPadding(dp(6),dp(5),dp(6),dp(5));
        back=button("‹","Voltar",()->{if(web!=null&&web.canGoBack())web.goBack();});
        forward=button("›","Avançar",()->{if(web!=null&&web.canGoForward())web.goForward();});
        refresh=button("↻","Recarregar ou parar",()->{if(web!=null){if(loading){web.stopLoading();finishLoading();}else web.reload();}});
        Button home=button("⌂","Página inicial Google",()->navigate(UrlPolicy.HOME));
        Button menu=button("⋮","Menu do navegador",()->{}); menu.setOnClickListener(v->showMenu(menu));
        for(Button b:new Button[]{back,forward,refresh,home,menu}){LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(46),1);bp.setMargins(dp(2),0,dp(2),0);controls.addView(b,bp);}
        root.addView(controls); setContentView(root); root.requestFocus(); updateShield();
    }
    private void createWeb() {
        WebView w=new WebView(this); web=w; w.setBackgroundColor(Color.WHITE);
        WebSettings s=w.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setAllowFileAccessFromFileURLs(false); s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW); s.setSafeBrowsingEnabled(true); s.setMediaPlaybackRequiresUserGesture(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false); s.setSupportMultipleWindows(false); s.setGeolocationEnabled(false);
        s.setUseWideViewPort(true); s.setLoadWithOverviewMode(true); s.setBuiltInZoomControls(true); s.setDisplayZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT); s.setTextZoom(100); s.setSaveFormData(false);
        CookieManager.getInstance().setAcceptCookie(true); CookieManager.getInstance().setAcceptThirdPartyCookies(w,false);
        w.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){
                String url=req.getUrl().toString(); if(UrlPolicy.https(url))return false;
                if(req.isForMainFrame()) showMessage("Endereço não HTTPS ou protocolo não suportado."); return true;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                if(adBlock&&!req.isForMainFrame()&&UrlPolicy.blocked(req.getUrl().getHost(),blockedHosts)){
                    blockedCount.incrementAndGet();
                    return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
                } return null;
            }
            @Override public void onPageStarted(WebView v,String url,android.graphics.Bitmap icon){
                if(v!=web)return; mainError=false; loading=true; hideMessage(); updateAddress(url); progress.setVisibility(View.VISIBLE); refresh.setText("×"); updateNavigation();
            }
            @Override public void onPageFinished(WebView v,String url){if(v==web){updateAddress(v.getUrl());finishLoading();}}
            @Override public void doUpdateVisitedHistory(WebView v,String url,boolean reload){if(v==web){updateAddress(url);updateNavigation();}}
            @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError error){if(v==web&&req.isForMainFrame()){mainError=true;showMessage("Não foi possível abrir a página. Confira a conexão e tente novamente.");finishLoading();}}
            @Override public void onReceivedSslError(WebView v,SslErrorHandler handler,SslError error){handler.cancel();if(v==web){mainError=true;showMessage("Certificado inválido. Conexão bloqueada.");finishLoading();}}
            @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
                if(v==web){content.removeView(v);web=null;v.destroy();loading=false;createWeb();finishLoading();showMessage("A página foi encerrada pelo sistema. Digite o endereço para tentar novamente.");}return true;
            }
        });
        w.setWebChromeClient(new WebChromeClient(){
            @Override public void onProgressChanged(WebView v,int value){if(v==web){progress.setProgress(value);updateShield();}}
            @Override public void onPermissionRequest(PermissionRequest request){request.deny();}
        });
        w.setDownloadListener((url,agent,disposition,mime,length)->download(url,agent,disposition,mime));
        content.addView(w,new FrameLayout.LayoutParams(-1,-1));
    }
    private void submit(){String url=UrlPolicy.address(address.getText().toString()); if(url==null){showMessage("Endereço inválido ou protocolo não suportado.");return;}navigate(url);}
    private void navigate(String url){if(web==null||!UrlPolicy.https(url)){showMessage("Somente endereços HTTPS são aceitos.");return;}address.clearFocus();root.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);web.loadUrl(url);address.setText(url);}
    private void updateAddress(String url){if(url!=null&&!address.hasFocus())address.setText(url);}
    private void updateNavigation(){back.setEnabled(web!=null&&web.canGoBack());forward.setEnabled(web!=null&&web.canGoForward());back.setAlpha(back.isEnabled()?1f:.4f);forward.setAlpha(forward.isEnabled()?1f:.4f);}
    private void finishLoading(){loading=false;progress.setVisibility(View.INVISIBLE);refresh.setText("↻");updateNavigation();updateShield();}
    private void showMessage(String value){if(!closed){message.setText(value);message.setVisibility(View.VISIBLE);}}
    private void hideMessage(){message.setVisibility(View.GONE);}
    private void updateShield(){shield.setText(adBlock?"ADBLOCK • "+blockedCount.get():"ADBLOCK OFF");shield.setTextColor(adBlock?GREEN:MUTED);}
    private void toggleBlock(){adBlock=!adBlock;prefs.edit().putBoolean("adblock",adBlock).apply();updateShield();if(web!=null&&UrlPolicy.https(web.getUrl()))web.reload();}
    private void showMenu(View anchor){
        PopupMenu menu=new PopupMenu(this,anchor);
        menu.getMenu().add(0,1,0,adBlock?"Desativar AdBlock":"Ativar AdBlock");
        menu.getMenu().add(0,2,1,"Adicionar aos favoritos");menu.getMenu().add(0,3,2,"Favoritos");menu.getMenu().add(0,4,3,"Copiar endereço");
        menu.getMenu().add(0,5,4,"Limpar dados de navegação");menu.getMenu().add(0,6,5,"Sobre o NEXUS");
        menu.setOnMenuItemClickListener(item->{switch(item.getItemId()){
            case 1:toggleBlock();break;case 2:addFavorite();break;case 3:showFavorites();break;
            case 4:if(web!=null&&UrlPolicy.https(web.getUrl())){((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Endereço",web.getUrl()));toast("Endereço copiado");}break;
            case 5:clearBrowsing();break;case 6:new AlertDialog.Builder(this).setTitle("NEXUS Browser 1.0.0").setMessage("Navegador independente baseado no Android WebView. Google é o buscador padrão. Bloqueio local de "+blockedHosts.size()+" domínios, não de todos os anúncios. O contador registra requisições bloqueadas nesta sessão, não anúncios individuais. Apenas HTTPS. Sem serviços em segundo plano. Não afiliado ao Google.").setPositiveButton("OK",null).show();break;
            default:return false;}return true;});menu.show();
    }
    private JSONArray favorites(){try{return new JSONArray(prefs.getString("favorites","[]"));}catch(Exception e){return new JSONArray();}}
    private void addFavorite(){if(web==null||!UrlPolicy.https(web.getUrl())||mainError)return;try{JSONArray a=favorites();String url=web.getUrl();for(int i=0;i<a.length();i++)if(url.equals(a.getJSONObject(i).optString("url"))){toast("Já está nos favoritos");return;}if(a.length()>=100){toast("Limite de 100 favoritos");return;}String title=web.getTitle();a.put(new JSONObject().put("url",url).put("title",title==null||title.isEmpty()?url:title));prefs.edit().putString("favorites",a.toString()).apply();toast("Favorito salvo");}catch(Exception e){toast("Não foi possível salvar");}}
    private void showFavorites(){JSONArray a=favorites();if(a.length()==0){toast("Nenhum favorito salvo");return;}String[] labels=new String[a.length()];for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);labels[i]=o==null?"Favorito inválido":o.optString("title");}new AlertDialog.Builder(this).setTitle("Favoritos").setItems(labels,(d,i)->{JSONObject o=a.optJSONObject(i);if(o!=null)navigate(o.optString("url"));}).setNeutralButton("Excluir",(d,i)->new AlertDialog.Builder(this).setTitle("Excluir favorito").setItems(labels,(x,index)->{a.remove(index);prefs.edit().putString("favorites",a.toString()).apply();toast("Favorito excluído");}).setNegativeButton("Cancelar",null).show()).setNegativeButton("Fechar",null).show();}
    private void clearBrowsing(){new AlertDialog.Builder(this).setTitle("Limpar dados de navegação?").setMessage("Remove cookies, cache, armazenamento de sites e histórico desta sessão. Você poderá sair de contas. Favoritos e arquivos baixados permanecem.").setNegativeButton("Cancelar",null).setPositiveButton("Limpar",(d,i)->{if(web!=null){WebView old=web;web=null;old.stopLoading();old.clearCache(true);old.clearHistory();old.clearFormData();content.removeView(old);old.destroy();}WebStorage.getInstance().deleteAllData();CookieManager.getInstance().removeAllCookies(value->{CookieManager.getInstance().flush();if(!closed){blockedCount.set(0);if(web==null)createWeb();navigate(UrlPolicy.HOME);toast("Limpeza solicitada ao WebView");}});}).show();}
    private void download(String url,String agent,String disposition,String mime){
        if(!UrlPolicy.https(url)){toast("Download bloqueado: somente HTTPS direto.");return;}
        String name=URLUtil.guessFileName(url,disposition,mime).replaceAll("[\\\\/\\p{Cntrl}]","_");
        new AlertDialog.Builder(this).setTitle("Baixar arquivo?").setMessage(name+"\n\nO download não envia os cookies da sessão e pode falhar em sites que exigem login.").setNegativeButton("Cancelar",null).setPositiveButton("Baixar",(d,i)->{
            try{DownloadManager.Request request=new DownloadManager.Request(Uri.parse(url));request.setTitle(name);request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                if(agent!=null)request.addRequestHeader("User-Agent",agent);if(mime!=null)request.setMimeType(mime);
                if(Build.VERSION.SDK_INT>=29)request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,name);else request.setDestinationInExternalFilesDir(this,Environment.DIRECTORY_DOWNLOADS,name);
                ((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(request);toast("Download iniciado");
            }catch(Exception e){toast("Não foi possível iniciar o download");}
        }).show();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private boolean openIntent(Intent intent){if(intent!=null&&Intent.ACTION_VIEW.equals(intent.getAction())&&intent.getData()!=null){String raw=intent.getDataString();if(raw!=null&&(raw.startsWith("http://")||raw.startsWith("https://"))){String url=UrlPolicy.address(raw);if(url!=null&&UrlPolicy.https(url)){navigate(url);return true;}}showMessage("Link externo não suportado.");}return false;}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);openIntent(intent);}
    @Override public void onBackPressed(){if(address.hasFocus()){address.clearFocus();root.requestFocus();return;}if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);if(web!=null)web.saveState(out);}
    @Override protected void onPause(){if(web!=null){web.onPause();web.pauseTimers();}super.onPause();}
    @Override protected void onResume(){super.onResume();if(web!=null){web.resumeTimers();web.onResume();}}
    @Override protected void onDestroy(){closed=true;if(web!=null){WebView old=web;web=null;old.stopLoading();content.removeView(old);old.destroy();}super.onDestroy();}
}
