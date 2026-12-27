package com.forn.cards;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import com.forn.cards.data.*;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private AppDatabase db;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private LinearLayout root, content, nav;
    private TextView pageTitle, subtitle;
    private String currentPage = "home";
    private List<CardRecord> cards = new ArrayList<>();
    private List<BreadOperation> operations = new ArrayList<>();
    private ActivityResultLauncher<String> exportLauncher;
    private ActivityResultLauncher<String[]> importLauncher;
    private static final int BG = 0xFF10172A, PANEL = 0xFF1B2742, WHITE = 0xFFFFFFFF,
            MUTED = 0xFFAAB6D0, BLUE = 0xFF3867F5, CYAN = 0xFF20C7D9,
            GREEN = 0xFF27C58B, RED = 0xFFF36B78;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        db = AppDatabase.get(this);
        exportLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), this::exportBackup);
        importLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::importBackup);
        buildShell();
        loadData();
    }

    private void buildShell() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout header = new LinearLayout(this); header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(18), dp(20), dp(12));
        TextView brand = text("فرن كاردز", 24, WHITE, true);
        subtitle = text("إدارة مخبز العيش البلدي", 13, MUTED, false);
        header.addView(brand); header.addView(subtitle);
        pageTitle = text("الرئيسية", 19, WHITE, true);
        pageTitle.setPadding(0, dp(14), 0, dp(4)); header.addView(pageTitle);
        root.addView(header);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(dp(16), dp(8), dp(16), dp(20));
        scroll.addView(content); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        nav = new LinearLayout(this); nav.setPadding(dp(8), dp(8), dp(8), dp(10)); nav.setBackgroundColor(0xFF151F35);
        String[][] items = {{"الرئيسية","home"},{"البطاقات","cards"},{"الصرف","ops"},{"التقارير","reports"},{"الإعدادات","settings"}};
        for (String[] item : items) {
            TextView b = text(item[0], 11, MUTED, true); b.setGravity(Gravity.CENTER);
            b.setPadding(dp(3), dp(10), dp(3), dp(10));
            b.setOnClickListener(v -> showPage(item[1]));
            nav.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(nav);
        setContentView(root);
    }

    private void loadData() {
        io.execute(() -> {
            List<CardRecord> c = db.cardDao().getAll();
            List<BreadOperation> o = db.operationDao().recent();
            runOnUiThread(() -> { cards = c; operations = o; showPage(currentPage); });
        });
    }

    private void showPage(String page) {
        currentPage = page; content.removeAllViews();
        String title = "الرئيسية";
        if (page.equals("cards")) title = "إدارة البطاقات";
        if (page.equals("ops")) title = "عمليات الصرف";
        if (page.equals("reports")) title = "التقارير والإحصائيات";
        if (page.equals("settings")) title = "الإعدادات والنسخ الاحتياطي";
        pageTitle.setText(title);
        switch (page) {
            case "cards": showCards(); break;
            case "ops": showOperations(); break;
            case "reports": showReports(); break;
            case "settings": showSettings(); break;
            default: showHome();
        }
    }

    private void showHome() {
        long now = System.currentTimeMillis();
        long start = dayStart(now), end = start + 86400000L;
        io.execute(() -> {
            int today = db.operationDao().totalBetween(start, end);
            int month = db.operationDao().totalBetween(monthStart(now), monthEnd(now));
            int count = db.cardDao().count();
            runOnUiThread(() -> {
                if (!currentPage.equals("home")) return;
                content.removeAllViews();
                addHero("لوحة متابعة المخبز", "ملخص سريع لحركة صرف الخبز");
                LinearLayout row = new LinearLayout(this);
                row.addView(statCard("عدد البطاقات", String.valueOf(count), "بطاقة مسجلة"), weight());
                row.addView(statCard("صرف اليوم", String.valueOf(today), "رغيف"), weight());
                content.addView(row);
                LinearLayout row2 = new LinearLayout(this);
                row2.addView(statCard("صرف الشهر", String.valueOf(month), "رغيف"), weight());
                row2.addView(statCard("آخر العمليات", String.valueOf(operations.size()), "عملية حديثة"), weight());
                content.addView(row2);
                addSection("اختصارات سريعة");
                addAction("＋  إضافة بطاقة تموين", () -> showAddCard());
                addAction("▣  تسجيل عملية صرف", () -> showIssuePicker());
                addAction("▤  عرض التقارير", () -> showPage("reports"));
                addSection("آخر عمليات الصرف");
                if (operations.isEmpty()) addEmpty("لا توجد عمليات صرف مسجلة حتى الآن.");
                else for (int i=0; i<Math.min(5, operations.size()); i++) addOperationRow(operations.get(i));
            });
        });
    }

    private void showCards() {
        addHero("بطاقات التموين", "إدارة بيانات العملاء والبطاقات والحصة اليومية");
        MaterialButton add = button("＋ إضافة بطاقة جديدة"); add.setOnClickListener(v -> showAddCard()); content.addView(add);
        EditText search = new EditText(this); search.setSingleLine(true); search.setHint("ابحث بالاسم أو رقم البطاقة");
        search.setTextColor(WHITE); search.setHintTextColor(MUTED); search.setPadding(dp(14), dp(8), dp(14), dp(8));
        content.addView(search, params(-1, dp(52)));
        LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); content.addView(list);
        renderCards(list, "");
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){ renderCards(list,s.toString().trim()); }
            public void afterTextChanged(Editable e){}
        });
    }

    private void renderCards(LinearLayout list, String query) {
        list.removeAllViews();
        boolean found = false;
        for (CardRecord c : cards) {
            if (!query.isEmpty() && !c.ownerName.toLowerCase().contains(query.toLowerCase()) && !c.cardNumber.contains(query)) continue;
            found = true;
            LinearLayout box = panel(); box.setPadding(dp(15),dp(13),dp(15),dp(13));
            TextView name = text(c.ownerName,17,WHITE,true);
            TextView info = text("رقم البطاقة: " + c.cardNumber + "   •   أفراد: " + c.members,12,MUTED,false);
            TextView quota = text("الحصة اليومية: " + c.dailyQuota + " رغيف",13,CYAN,true);
            box.addView(name); box.addView(info); box.addView(quota);
            LinearLayout actions = new LinearLayout(this);
            MaterialButton issue = smallButton("تسجيل صرف"); issue.setOnClickListener(v -> showIssueDialog(c));
            MaterialButton details = smallButton("تفاصيل"); details.setOnClickListener(v -> showCardDetails(c));
            MaterialButton edit = smallButton("تعديل"); edit.setOnClickListener(v -> showEditCard(c));
            MaterialButton delete = smallButton("حذف"); delete.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF9D4054));
            delete.setOnClickListener(v -> confirmDeleteCard(c));
            actions.addView(issue); actions.addView(details); actions.addView(edit); actions.addView(delete); box.addView(actions);
            list.addView(box, params(-1,-2)); space(list,8);
        }
        if (!found) addEmptyTo(list, "لا توجد بطاقات مطابقة. أضف بطاقة جديدة للبدء.");
    }

    private void showAddCard() {
        LinearLayout form = formBox();
        TextInputEditText number = field(form,"رقم بطاقة التموين");
        TextInputEditText owner = field(form,"اسم صاحب البطاقة");
        TextInputEditText phone = field(form,"رقم الهاتف (اختياري)");
        TextInputEditText members = field(form,"عدد أفراد البطاقة");
        TextInputEditText quota = field(form,"الحصة اليومية بالرغيف");
        TextInputEditText notes = field(form,"ملاحظات (اختياري)");
        members.setInputType(2); quota.setInputType(2); phone.setInputType(3);
        new MaterialAlertDialogBuilder(this).setTitle("إضافة بطاقة تموين")
            .setView(form).setNegativeButton("إلغاء",null).setPositiveButton("حفظ البطاقة",(d,w)->{
                String n=val(number), o=val(owner); int m=parse(members), q=parse(quota);
                if(n.isEmpty()||o.isEmpty()||m<1||q<1){ toast("أكمل رقم البطاقة والاسم وعدد الأفراد والحصة بشكل صحيح"); return; }
                CardRecord card = new CardRecord(n,o,val(phone),m,q,val(notes),System.currentTimeMillis());
                io.execute(()->{
                    try { db.cardDao().insert(card); refresh(); runOnUiThread(()->toast("تم حفظ البطاقة")); }
                    catch(Exception e){ runOnUiThread(()->toast("رقم البطاقة مسجل بالفعل أو توجد بيانات غير صحيحة")); }
                });
            }).show();
    }


    private void showEditCard(CardRecord card) {
        LinearLayout form = formBox();
        TextInputEditText number = field(form,"رقم بطاقة التموين"); number.setText(card.cardNumber);
        TextInputEditText owner = field(form,"اسم صاحب البطاقة"); owner.setText(card.ownerName);
        TextInputEditText phone = field(form,"رقم الهاتف (اختياري)"); phone.setText(card.phone);
        TextInputEditText members = field(form,"عدد أفراد البطاقة"); members.setInputType(2); members.setText(String.valueOf(card.members));
        TextInputEditText quota = field(form,"الحصة اليومية بالرغيف"); quota.setInputType(2); quota.setText(String.valueOf(card.dailyQuota));
        TextInputEditText notes = field(form,"ملاحظات (اختياري)"); notes.setText(card.notes);
        new MaterialAlertDialogBuilder(this).setTitle("تعديل بيانات البطاقة").setView(form)
            .setNegativeButton("إلغاء",null).setPositiveButton("حفظ التعديلات",(d,w)->{
                String n=val(number), o=val(owner); int m=parse(members), q=parse(quota);
                if(n.isEmpty()||o.isEmpty()||m<1||q<1){toast("راجع رقم البطاقة والاسم وعدد الأفراد والحصة");return;}
                card.cardNumber=n; card.ownerName=o; card.phone=val(phone); card.members=m; card.dailyQuota=q; card.notes=val(notes);
                io.execute(()->{
                    try { db.cardDao().update(card); refresh(); runOnUiThread(()->toast("تم تحديث بيانات البطاقة")); }
                    catch(Exception e){runOnUiThread(()->toast("تعذر التعديل: تأكد أن رقم البطاقة غير مكرر"));}
                });
            }).show();
    }

    private void confirmDeleteCard(CardRecord card) {
        new MaterialAlertDialogBuilder(this).setTitle("حذف البطاقة")
            .setMessage("هل تريد حذف بطاقة "+card.ownerName+"؟ سيظل سجل عمليات الصرف السابق محفوظًا.")
            .setNegativeButton("إلغاء",null).setPositiveButton("حذف",(d,w)->io.execute(()->{
                db.cardDao().deleteById(card.id); refresh(); runOnUiThread(()->toast("تم حذف البطاقة"));
            })).show();
    }

    private void showIssuePicker() {
        if(cards.isEmpty()){ toast("أضف بطاقة أولاً"); return; }
        String[] names = new String[cards.size()];
        for(int i=0;i<cards.size();i++) names[i]=cards.get(i).ownerName+" — "+cards.get(i).cardNumber;
        new MaterialAlertDialogBuilder(this).setTitle("اختر البطاقة").setItems(names,(d,w)->showIssueDialog(cards.get(w))).show();
    }

    private void showIssueDialog(CardRecord card) {
        LinearLayout form = formBox();
        TextView who = text(card.ownerName+"  •  "+card.cardNumber,15,CYAN,true); form.addView(who);
        TextInputEditText qty = field(form,"عدد الأرغفة المصروفة");
        qty.setInputType(2);
        TextInputEditText note = field(form,"ملاحظة (اختياري)");
        TextView remaining = text("جارٍ حساب المتبقي اليوم...",12,MUTED,false); form.addView(remaining);
        io.execute(()->{
            long s=dayStart(System.currentTimeMillis()), e=s+86400000L;
            int used=db.operationDao().cardTotalBetween(card.id,s,e);
            runOnUiThread(()->remaining.setText("المصروف اليوم: "+used+" / "+card.dailyQuota+" — المتبقي: "+Math.max(0,card.dailyQuota-used)));
        });
        new MaterialAlertDialogBuilder(this).setTitle("تسجيل صرف خبز").setView(form)
            .setNegativeButton("إلغاء",null).setPositiveButton("تأكيد الصرف",(d,w)->{
                int amount=parse(qty);
                if(amount<1){toast("أدخل كمية صحيحة");return;}
                io.execute(()->{
                    long now=System.currentTimeMillis(), s=dayStart(now), e=s+86400000L;
                    int used=db.operationDao().cardTotalBetween(card.id,s,e);
                    if(used+amount>card.dailyQuota){
                        runOnUiThread(()->toast("الكمية تتجاوز المتبقي من الحصة اليومية ("+Math.max(0,card.dailyQuota-used)+")"));
                        return;
                    }
                    db.runInTransaction(()->db.operationDao().insert(new BreadOperation(card.id,card.cardNumber,card.ownerName,amount,now,val(note))));
                    refresh(); runOnUiThread(()->toast("تم تسجيل صرف "+amount+" رغيف"));
                });
            }).show();
    }

    private void showCardDetails(CardRecord card) {
        io.execute(()->{
            long s=dayStart(System.currentTimeMillis()), e=s+86400000L;
            int used=db.operationDao().cardTotalBetween(card.id,s,e);
            runOnUiThread(()->new MaterialAlertDialogBuilder(this)
                .setTitle(card.ownerName)
                .setMessage("رقم البطاقة: "+card.cardNumber+"\nعدد الأفراد: "+card.members+"\nالحصة اليومية: "+card.dailyQuota+" رغيف\nالمصروف اليوم: "+used+" رغيف\nالمتبقي اليوم: "+Math.max(0,card.dailyQuota-used)+" رغيف\nالهاتف: "+(card.phone==null||card.phone.isEmpty()?"غير مسجل":card.phone)+"\nملاحظات: "+(card.notes==null?"":card.notes))
                .setPositiveButton("حسنًا",null).show());
        });
    }

    private void showOperations() {
        addHero("سجل الصرف", "أحدث عمليات صرف الخبز المسجلة على الجهاز");
        MaterialButton issue=button("＋ تسجيل عملية صرف"); issue.setOnClickListener(v->showIssuePicker()); content.addView(issue);
        if(operations.isEmpty()) addEmpty("لا توجد عمليات حتى الآن.");
        else for(BreadOperation op:operations) addOperationRow(op);
    }

    private void addOperationRow(BreadOperation op) {
        LinearLayout box=panel(); box.setPadding(dp(14),dp(12),dp(14),dp(12));
        box.addView(text(op.ownerName,15,WHITE,true));
        box.addView(text("بطاقة "+op.cardNumber+"  •  "+op.quantity+" رغيف",13,CYAN,true));
        box.addView(text(dateTime(op.timestamp)+(op.note==null||op.note.isEmpty()?"":"  •  "+op.note),11,MUTED,false));
        content.addView(box,params(-1,-2)); space(content,7);
    }

    private void showReports() {
        addHero("تقارير المخبز", "ملخص كميات الصرف حسب الفترات الزمنية");
        long now=System.currentTimeMillis();
        addReportTile("إجمالي صرف اليوم", dayStart(now), dayStart(now)+86400000L);
        addReportTile("إجمالي صرف هذا الشهر", monthStart(now), monthEnd(now));
        addReportTile("إجمالي صرف آخر 7 أيام", dayStart(now)-6*86400000L, dayStart(now)+86400000L);
        addSection("ملاحظات التقارير");
        addText("الأرقام محسوبة من عمليات الصرف التي تم تسجيلها داخل التطبيق فقط. راجع السجلات الرسمية المعتمدة عند الحاجة.");
    }

    private void addReportTile(String label,long start,long end) {
        io.execute(()->{
            int total=db.operationDao().totalBetween(start,end);
            runOnUiThread(()->{
                LinearLayout box=panel(); box.setPadding(dp(16),dp(15),dp(16),dp(15));
                box.addView(text(label,14,MUTED,true));
                box.addView(text(total+" رغيف",25,WHITE,true));
                content.addView(box,0,params(-1,-2)); spaceAtTop();
            });
        });
    }

    private void showSettings() {
        addHero("إعدادات وبيانات التطبيق", "تحكم في النسخ الاحتياطي وسلامة بيانات المخبز");
        addAction("⬇  تصدير نسخة احتياطية JSON",()->exportLauncher.launch("forn-cards-backup.json"));
        addAction("⬆  استعادة نسخة احتياطية JSON",()->new MaterialAlertDialogBuilder(this)
            .setTitle("استعادة البيانات").setMessage("سيتم استبدال البيانات الحالية بالبيانات الموجودة في ملف النسخة الاحتياطية. تأكد من تصدير نسخة حديثة أولاً.")
            .setNegativeButton("إلغاء",null).setPositiveButton("اختيار ملف",(d,w)->importLauncher.launch(new String[]{"application/json","text/*"})).show());
        addAction("تحديث البيانات",this::refresh);
        addSection("عن التطبيق");
        addText("فرن كاردز — إصدار 1.0.0\nنظام محلي مساعد لإدارة سجلات بطاقات وحصص وصرف الخبز. لا يتصل بمنظومة التموين ولا ينفذ عمليات صرف حكومية.");
        addText("احرص على حماية بيانات العملاء، ولا تشارك ملفات النسخ الاحتياطي إلا مع الأشخاص المصرح لهم.");
    }

    private void exportBackup(Uri uri) {
        if(uri==null)return;
        io.execute(()->{
            try {
                JSONObject rootJson=new JSONObject(); rootJson.put("app","FornCards"); rootJson.put("schema",1); rootJson.put("createdAt",System.currentTimeMillis());
                JSONArray ca=new JSONArray();
                for(CardRecord c:db.cardDao().getAll()){
                    JSONObject x=new JSONObject(); x.put("id",c.id); x.put("cardNumber",c.cardNumber); x.put("ownerName",c.ownerName);
                    x.put("phone",c.phone); x.put("members",c.members); x.put("dailyQuota",c.dailyQuota); x.put("notes",c.notes); x.put("createdAt",c.createdAt); ca.put(x);
                }
                JSONArray oa=new JSONArray();
                for(BreadOperation o:db.operationDao().all()){
                    JSONObject x=new JSONObject(); x.put("id",o.id); x.put("cardId",o.cardId); x.put("cardNumber",o.cardNumber); x.put("ownerName",o.ownerName);
                    x.put("quantity",o.quantity); x.put("timestamp",o.timestamp); x.put("note",o.note); oa.put(x);
                }
                rootJson.put("cards",ca); rootJson.put("operations",oa);
                try(OutputStream out=getContentResolver().openOutputStream(uri)){out.write(rootJson.toString(2).getBytes("UTF-8"));}
                runOnUiThread(()->toast("تم إنشاء النسخة الاحتياطية"));
            }catch(Exception e){runOnUiThread(()->toast("تعذر إنشاء النسخة الاحتياطية"));}
        });
    }

    private void importBackup(Uri uri) {
        if(uri==null)return;
        io.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                ByteArrayOutputStream b=new ByteArrayOutputStream(); byte[] buf=new byte[4096]; int n;
                while((n=in.read(buf))>0)b.write(buf,0,n);
                JSONObject json=new JSONObject(b.toString("UTF-8"));
                if(json.optInt("schema",-1)!=1)throw new Exception("Unsupported backup");
                JSONArray ca=json.getJSONArray("cards"), oa=json.getJSONArray("operations");
                List<CardRecord> newCards=new ArrayList<>(); List<BreadOperation> newOps=new ArrayList<>();
                for(int i=0;i<ca.length();i++){
                    JSONObject x=ca.getJSONObject(i);
                    String number=x.getString("cardNumber"), owner=x.getString("ownerName");
                    int members=x.getInt("members"), quota=x.getInt("dailyQuota");
                    if(number.trim().isEmpty()||owner.trim().isEmpty()||members<1||quota<1)throw new Exception("Invalid card");
                    newCards.add(new CardRecord(number,owner,x.optString("phone",""),members,quota,x.optString("notes",""),x.optLong("createdAt")));
                }
                Map<String,Long> ids=new HashMap<>();
                db.runInTransaction(()->{
                    db.operationDao().deleteAll(); db.cardDao().deleteAll();
                    for(CardRecord c:newCards){long id=db.cardDao().insert(c);ids.put(c.cardNumber,id);}
                    for(int i=0;i<oa.length();i++){
                        try{
                            JSONObject x=oa.getJSONObject(i); String number=x.getString("cardNumber");
                            Long id=ids.get(number); if(id==null)continue;
                            db.operationDao().insert(new BreadOperation(id,number,x.optString("ownerName",""),x.getInt("quantity"),x.getLong("timestamp"),x.optString("note","")));
                        }catch(Exception ignored){}
                    }
                });
                refresh(); runOnUiThread(()->toast("تمت استعادة النسخة الاحتياطية"));
            }catch(Exception e){runOnUiThread(()->toast("ملف النسخة غير صالح أو تعذرت قراءته"));}
        });
    }

    private void refresh(){loadData();}

    private void addHero(String title,String desc){
        LinearLayout box=panel(); box.setPadding(dp(18),dp(18),dp(18),dp(18));
        box.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF233B69));
        box.addView(text(title,20,WHITE,true)); box.addView(text(desc,12,0xFFD6E2FF,false));
        content.addView(box,params(-1,-2)); space(content,12);
    }
    private LinearLayout statCard(String title,String value,String unit){
        LinearLayout box=panel(); box.setPadding(dp(13),dp(14),dp(13),dp(14));
        box.addView(text(title,12,MUTED,true)); box.addView(text(value,26,WHITE,true)); box.addView(text(unit,11,CYAN,false));
        LinearLayout.LayoutParams p=weight(); p.setMargins(dp(3),0,dp(3),dp(8)); box.setLayoutParams(p); return box;
    }
    private void addSection(String s){TextView t=text(s,16,WHITE,true);t.setPadding(0,dp(12),0,dp(8));content.addView(t);}
    private void addAction(String label,Runnable action){
        MaterialButton b=smallButton(label); b.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT); b.setOnClickListener(v->action.run());
        content.addView(b,params(-1,dp(54))); space(content,7);
    }
    private void addText(String s){TextView t=text(s,12,MUTED,false);t.setPadding(dp(4),dp(6),dp(4),dp(12));content.addView(t);}
    private void addEmpty(String s){addEmptyTo(content,s);}
    private void addEmptyTo(LinearLayout target,String s){TextView t=text(s,13,MUTED,false);t.setGravity(Gravity.CENTER);t.setPadding(dp(15),dp(24),dp(15),dp(24));target.addView(t);}
    private void space(LinearLayout l,int h){View v=new View(this);l.addView(v,params(1,dp(h)));}
    private void spaceAtTop(){View v=new View(this);content.addView(v,0,params(1,dp(8)));}
    private LinearLayout panel(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setBackgroundResource(com.forn.cards.R.drawable.bg_panel);l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);return l;}
    private LinearLayout formBox(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(8),dp(6),dp(8),dp(2));l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);return l;}
    private TextInputEditText field(LinearLayout parent,String hint){
        TextInputLayout wrap=new TextInputLayout(this);wrap.setHint(hint);wrap.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText e=new TextInputEditText(wrap.getContext());e.setSingleLine(true);wrap.addView(e);
        LinearLayout.LayoutParams p=params(-1,-2);p.bottomMargin=dp(5);parent.addView(wrap,p);return e;
    }
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,1);return t;}
    private MaterialButton button(String s){MaterialButton b=new MaterialButton(this);b.setText(s);b.setTextColor(WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BLUE));b.setCornerRadius(dp(14));return b;}
    private MaterialButton smallButton(String s){MaterialButton b=button(s);b.setTextSize(12);b.setMinHeight(dp(42));b.setInsetTop(0);b.setInsetBottom(0);return b;}
    private LinearLayout.LayoutParams params(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,-2,1);}
    private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private String val(TextInputEditText e){return e.getText()==null?"":e.getText().toString().trim();}
    private int parse(TextInputEditText e){try{return Integer.parseInt(val(e));}catch(Exception x){return 0;}}
    private long dayStart(long t){Calendar c=Calendar.getInstance();c.setTimeInMillis(t);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);return c.getTimeInMillis();}
    private long monthStart(long t){Calendar c=Calendar.getInstance();c.setTimeInMillis(t);c.set(Calendar.DAY_OF_MONTH,1);return dayStart(c.getTimeInMillis());}
    private long monthEnd(long t){Calendar c=Calendar.getInstance();c.setTimeInMillis(t);c.set(Calendar.DAY_OF_MONTH,1);c.add(Calendar.MONTH,1);return dayStart(c.getTimeInMillis());}
    private String dateTime(long t){return new SimpleDateFormat("yyyy/MM/dd  hh:mm a",new Locale("ar")).format(new Date(t));}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
