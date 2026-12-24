# Dream Weather R8 规则（尽量少写，依赖库自带 consumer rules）

# kotlinx.serialization：保留 @Serializable 类的生成序列化器入口
-keepclassmembers @kotlinx.serialization.Serializable class io.github.xiangli0914.dreamweather.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}

# WorkManager 内部使用 Room（WorkDatabase_Impl 通过反射构造），R8 full mode 必须保留无参构造函数
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { <init>(); }
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Release 包移除 Log.v / Log.d 调用
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
