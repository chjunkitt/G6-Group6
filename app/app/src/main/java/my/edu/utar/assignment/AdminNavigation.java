package my.edu.utar.assignment;

import android.content.Intent;
import android.graphics.Typeface;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

final class AdminNavigation {
    private AdminNavigation() {}
    static void bind(AppCompatActivity a, int selected) {
        int[] tabs={R.id.navHome,R.id.navReports,R.id.navProfile};
        int[] icons={R.id.iconHome,R.id.iconReports,R.id.iconProfile};
        int[] labels={R.id.textHome,R.id.textReports,R.id.textProfile};
        Class<?>[] destinations={AdminMainActivity.class,AdminActivity.class,AdminProfileActivity.class};
        for(int i=0;i<tabs.length;i++) {
            final int index=i;
            int color=ContextCompat.getColor(a,i==selected?R.color.primary_blue:R.color.text_secondary);
            ((ImageView)a.findViewById(icons[i])).setColorFilter(color);
            TextView label=a.findViewById(labels[i]); label.setTextColor(color);
            label.setTypeface(null,i==selected?Typeface.BOLD:Typeface.NORMAL);
            a.findViewById(tabs[i]).setOnClickListener(v->{
                if(index==selected)return;
                a.startActivity(new Intent(a,destinations[index]).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
                a.finish();
            });
        }
    }
}
