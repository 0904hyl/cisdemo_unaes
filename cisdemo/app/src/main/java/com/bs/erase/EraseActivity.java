package com.bs.erase;

import android.content.ContentResolver;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.content.res.AssetManager;
import android.widget.Toast;
import android.widget.Button;
import android.widget.ImageView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.bs.cisdemo.R;


import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EraseActivity extends AppCompatActivity {
    private static final String TAG = "EraseActivity";

    //加载运行环境
    static {
        System.loadLibrary("rknnrt");
        System.loadLibrary("opencv_world");
        System.loadLibrary("erase");
    }


    private ImageView imageView;
    private Button processButton;
    private Uri selectedImageUri;
    private Bitmap originalBitmap;
    // 单线程串行后台队列，避免并发占满资源
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private volatile boolean modelReady = false;
    private volatile boolean modelLoading = false;
    private volatile boolean runningErase = false;
    private final Object stateLock = new Object();

    private static final String MODEL_PATH = "Release_reconstruction_70_refinex.htr";
    private static final String FOOTER_MAGIC_STR = "HTRPKG1!";
    private static final int FOOTER_SIZE = 8 + 8 + 8; // 24
    private static final int MAX_META_BYTES = 2 * 1024 * 1024;

    @Override
    protected void onCreate(Bundle savedInstanceState) { //主入口
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_erase);

        // 初始化视图
        imageView = (ImageView) findViewById(R.id.es_image);
        processButton = (Button) findViewById(R.id.es_button);
        processButton.setEnabled(false);

        // 图片选择点击事件
        imageView.setOnClickListener(v -> openImagePicker());

        // 处理按钮点击事件
        processButton.setOnClickListener(v -> processImage());

        // 冷启动预加载模型（后台线程），完成后才允许点击
        preloadModel();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        bg.shutdownNow();
    }

    //跳转到相册选择图片
    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        startActivityForResult(intent, 1);
    }

    private void preloadModel() {
        if (!setModelLoading(true)) return;
        Log.i(TAG, "[PRELOAD] 开始后台加载模型");
        bg.execute(() -> {
            try {
                HtrCache.INSTANCE.getOrLoad(getAssets(), getFilesDir()); //调用入口
                modelReady = true;
                Log.i(TAG, "[PRELOAD] 模型就绪");
                runOnUiThread(() -> processButton.setEnabled(true));
            } catch (Exception e) {
                Log.e(TAG, "[PRELOAD] 模型加载失败", e);
                runOnUiThread(() -> Toast.makeText(this, "模型加载失败，请重启应用", Toast.LENGTH_LONG).show());
            } finally {
                setModelLoading(false);
            }
        });
    }

    private boolean setModelLoading(boolean v) {
        synchronized (stateLock) {
            if (v) {
                if (modelLoading) return false;
                modelLoading = true;
            } else {
                modelLoading = false;
            }
            return true;
        }
    }

    //擦除图片算法
    private void processImage() {
        // UI 线程只做状态判断，耗时工作放后台
        if (modelLoading) {
            Toast.makeText(this, "模型初始化中，请稍候…", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!modelReady) {
            Toast.makeText(this, "模型未就绪，稍后重试", Toast.LENGTH_SHORT).show();
            return;
        }
        if (runningErase) {
            Toast.makeText(this, "正在处理上一张，请稍候…", Toast.LENGTH_SHORT).show();
            return;
        }
        if (originalBitmap == null) {
            Toast.makeText(this, "请先选择图片", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!setRunningErase(true)) return;
        bg.execute(() -> {
        try {
            // 1. 将 Bitmap 转换为字节数组
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            originalBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            byte[] imageBytes = stream.toByteArray();

                // 2. 读取并解码 HTR 模型（冷启动加载一次，热启动复用内存）
                HtrModel htrModel = HtrCache.INSTANCE.getOrLoad(getAssets(), getFilesDir());

                /**
                 * 传入cpp入口
                 */

                // 3. 调 JNI：传入乱序明文块、block_order、block_lengths，由 native 反排并整体反转后加载 rknn
                byte[] processedBytes = eraseImage(
                        imageBytes,
                        htrModel.shuffledBuffer,
                        htrModel.meta.blockOrder,
                        htrModel.meta.blockLengths,
                        htrModel.meta.modelPlainLength,
                        htrModel.meta.blockSize
                );

                // 4. 将处理后的字节数组转换为 Bitmap 并回主线程更新 UI
            Bitmap processedBitmap = BitmapFactory.decodeByteArray(processedBytes, 0, processedBytes.length);

            // 5. 保存处理后的图片到原始图片所在文件夹
            String savedPath = saveProcessedImage(processedBitmap, selectedImageUri);
            if (savedPath != null) {
                System.out.println("图片已保存至: " + savedPath);
            }
            
            runOnUiThread(() -> imageView.setImageBitmap(processedBitmap));
        } catch (Exception e) {
                Log.e(TAG, "processImage 失败", e);
                runOnUiThread(() -> Toast.makeText(this, "处理失败，请重试", Toast.LENGTH_SHORT).show());
            } finally {
                setRunningErase(false);
            }
        });
    }

    // 跳转到相册选择图片的回调函数
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1 && resultCode == RESULT_OK && data != null) {
            selectedImageUri = data.getData();
            try {
                // 从 URI 获取 Bitmap 并显示
                ContentResolver resolver = getContentResolver();
                originalBitmap = MediaStore.Images.Media.getBitmap(resolver, selectedImageUri);
                imageView.setImageBitmap(originalBitmap);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    //加载JNI
    // imageData: 原始待处理图片字节; shuffledBlocks: 乱序的明文模型块(DirectByteBuffer);
    // blockOrder: 每个文件块对应的原始块索引; blockLengths: 每个块实际长度;
    // modelPlainLength: 原始模型总长度; blockSize: 标准块大小(生成脚本 block_size)
    public native byte[] eraseImage(byte[] imageData, ByteBuffer shuffledBlocks, int[] blockOrder, int[] blockLengths, int modelPlainLength, int blockSize);

    // ============================ HTR decode helpers ============================

    /**
     * 加载并解密 HTR 模型文件（单文件模式，密钥参数直接包含在 meta 中）
     * 流程：复制 assets 到内部存储 -> 解析 footer -> 读取 meta（含 mask/rotate_bits）-> 流式解密 -> 返回乱序明文 DirectByteBuffer
     */
    private static HtrModel loadHtrModel(AssetManager am, File filesDir) throws Exception {
        // 步骤1：将 assets 中的 .htr 文件流式复制到内部存储，避免一次性读入内存导致 OOM
        File cached = new File(filesDir, MODEL_PATH);
        // 如果已存在旧文件，先删除（避免使用过期缓存）
        if (cached.exists() && !cached.delete()) {
            Log.w(TAG, "[PRELOAD] 删除旧模型文件失败，继续覆盖");
        }
        // 从 assets 复制到内部文件系统
        copyAssetToFile(am, MODEL_PATH, cached);
        Log.i(TAG, "[PRELOAD] 已复制到内部文件: " + cached.getAbsolutePath() + " size=" + cached.length());

        try (RandomAccessFile raf = new RandomAccessFile(cached, "r")) {
            // 步骤2：读取文件尾部 footer（固定 24 字节）
            long fileLen = raf.length();
            if (fileLen < FOOTER_SIZE) {
                throw new IllegalStateException("HTR 文件过小");
            }

            // footer 结构：MAGIC(8字节='HTRPKG1!') + enc_len(8字节 uint64 小端) + meta_len(8字节 uint64 小端)
            raf.seek(fileLen - FOOTER_SIZE); // 定位到文件末尾前 24 字节
            byte[] footer = new byte[FOOTER_SIZE];
            raf.readFully(footer);
            // 解析 magic 字符串（前 8 字节）
            String magic = new String(footer, 0, 8, StandardCharsets.US_ASCII);
            // 解析 enc_len（偏移 8，8 字节小端 uint64）
            long encLen = toLongLE(footer, 8);
            // 解析 meta_len（偏移 16，8 字节小端 uint64）
            long metaLen = toLongLE(footer, 16);
            Log.i(TAG, "[FOOTER] magic=" + magic + " encLen=" + encLen + " metaLen=" + metaLen);

            // 校验 magic 是否正确
            if (!FOOTER_MAGIC_STR.equals(magic)) {
                throw new IllegalStateException("HTR magic 不匹配: " + magic);
            }
            // 校验长度：enc_len + meta_len + footer(24) 应等于文件总长度
            if (encLen <= 0 || metaLen <= 0 || encLen + metaLen + FOOTER_SIZE != fileLen) {
                throw new IllegalStateException("长度校验失败 encLen=" + encLen + " metaLen=" + metaLen + " fileLen=" + fileLen);
            }

            // 步骤3：读取 meta JSON（位于 enc_blocks 之后，包含 mask 和 rotate_bits 等解密参数）
            long metaStart = encLen; // meta 起始位置 = 加密数据长度
            if (metaLen > MAX_META_BYTES) {
                throw new IllegalStateException("meta 过大: " + metaLen);
            }

            // 读取 meta JSON 字符串
            byte[] metaBuf = new byte[(int) metaLen];
            raf.seek(metaStart);
            raf.readFully(metaBuf);
            String metaJsonStr = new String(metaBuf, StandardCharsets.UTF_8);
            // 解析 meta JSON，提取 block_size、num_blocks、block_order、block_lengths、mask、rotate_bits 等
            Meta meta = parseMetaFromJson(metaJsonStr, (int) encLen); // meta 内含解密参数 mask/rotate_bits

            Log.i(TAG, String.format(Locale.US,
                    "[META] block_size=%d num_blocks=%d plain_len=%d enc_len=%d order_len=%d mask=%d rotate_bits=%d",
                    meta.blockSize, meta.blockCount, meta.modelPlainLength, meta.blocksLength, meta.blockOrder.length,
                    meta.mask & 0xFF, meta.rotateBits));

            // 步骤4：流式解密到 DirectByteBuffer（保持文件中的乱序，不在此处重排）
            // 分配直接内存缓冲区，避免堆内存压力
            ByteBuffer directBuf = ByteBuffer.allocateDirect(meta.blocksLength);
            directBuf.order(ByteOrder.nativeOrder()); // 使用本地字节序

            // 从文件开头开始读取加密数据
            raf.seek(0);
            byte[] chunk = new byte[64 * 1024]; // 64KB 缓冲区，用于流式读取
            int maskByte = meta.mask & 0xFF; // 解密用 XOR 掩码
            long readPos = 0; // 已读取总字节数
            // 按块顺序读取（文件中的顺序就是乱序后的顺序）
            for (int blk = 0; blk < meta.blockCount; blk++) {
                int blkLen = meta.blockLengths[blk]; // 当前块的实际长度
                int remaining = blkLen;
                // 分块读取，避免一次性读取大块
                while (remaining > 0) {
                    int toRead = Math.min(chunk.length, remaining); // 本次读取长度
                    int n = raf.read(chunk, 0, toRead);
                    if (n <= 0) throw new IllegalStateException("读取块数据异常 blk=" + blk);
                    // 对每个字节执行解密：先循环右移，再 XOR mask
                    // Python 加密：XOR(mask) + 左循环位移 rotate_bits
                    // Java 解密：循环右移 rotate_bits + XOR(mask)（与加密操作互逆）
                    for (int i = 0; i < n; i++) {
                        int b = chunk[i] & 0xFF; // 转为无符号整数
                        int r = rotateRightByte(b, meta.rotateBits); // 解密第一步：右移还原
                        chunk[i] = (byte) (r ^ maskByte); // 解密第二步：XOR 掩码还原
                    }
                    // 将解密后的数据写入 DirectByteBuffer
                    directBuf.put(chunk, 0, n);
                    readPos += n;
                    remaining -= n;
                }
            }

            // 校验读取长度是否与 enc_len 一致
            if (readPos != meta.blocksLength) {
                throw new IllegalStateException("读取长度不一致 readPos=" + readPos + " encLen=" + meta.blocksLength);
            }

            // 重置缓冲区位置，供后续读取
            directBuf.rewind();
            Log.i(TAG, String.format(Locale.US,
                    "[DECODE] 乱序明文长度=%d 头部预览=%s", meta.blocksLength, hexPreviewDirect(directBuf, 8)));
            // 返回乱序明文和元数据（JNI 层会按 block_order 重排并整体反转）
            return new HtrModel(directBuf, meta);
        }
    }


    private boolean setRunningErase(boolean v) {
        synchronized (stateLock) {
            if (v) {
                if (runningErase) return false;
                runningErase = true;
            } else {
                runningErase = false;
            }
        }
        runOnUiThread(() -> processButton.setEnabled(!runningErase && modelReady));
        return true;
    }

    /**
     * 解析 meta JSON，提取块信息和解密参数
     * meta 包含：块大小、块数量、原始模型长度、块顺序数组、每块长度数组、mask、rotate_bits
     */
    private static Meta parseMetaFromJson(String metaJson, int encLen) throws Exception {
        JSONObject json = new JSONObject(metaJson);
        // 提取块大小（每个块的标准大小，最后一块可能不足）
        int blockSize = json.getInt("block_size");
        // 提取块总数
        int blockCount = json.getInt("num_blocks");
        // 提取原始模型长度（解密并重排后的长度）
        int modelPlainLength = json.getInt("original_size");
        // 提取块顺序数组（表示文件中第 i 个块对应原始模型的第 order[i] 个块）
        JSONArray orderArr = json.getJSONArray("block_order");
        // 提取每块的实际长度数组（最后一块可能小于 blockSize）
        JSONArray lenArr = json.getJSONArray("block_lengths");
        // 提取解密参数：mask（单字节整数，1-255）和 rotate_bits（1-7）
        int maskInt = json.getInt("mask");
        if (maskInt < 1 || maskInt > 255) {
            throw new IllegalStateException("mask 应在 1-255 范围内，实际值=" + maskInt);
        }
        byte mask = (byte) (maskInt & 0xFF);
        int rotateBits = json.getInt("rotate_bits");
        if (rotateBits < 1 || rotateBits > 7) {
            throw new IllegalStateException("rotate_bits 应在 1-7 范围内，实际值=" + rotateBits);
        }
        rotateBits = rotateBits & 7; // 确保在 0-7 范围内
        // 解析块顺序数组
        int[] order = new int[orderArr.length()];
        for (int i = 0; i < orderArr.length(); i++) {
            order[i] = orderArr.getInt(i);
        }
        // 解析每块长度数组，并计算总和用于校验
        int[] lengths = new int[lenArr.length()];
        int sum = 0;
        for (int i = 0; i < lenArr.length(); i++) {
            lengths[i] = lenArr.getInt(i);
            sum += lengths[i];
        }
        // 校验：所有块长度之和应等于加密数据总长度
        if (sum != encLen) {
            throw new IllegalStateException("block_lengths 求和不等于 enc_len, sum=" + sum + " enc_len=" + encLen);
        }
        return new Meta(blockSize, blockCount, modelPlainLength, order, lengths, encLen, mask, rotateBits);
    }

    /**
     * 从字节数组读取 8 字节小端序 uint64
     * 用于解析 footer 中的 enc_len 和 meta_len
     */
    private static long toLongLE(byte[] buf, int offset) {
        // 小端序：最低位字节在 offset，最高位字节在 offset+7
        return ((long) buf[offset] & 0xFF) |                    // 字节 0 (最低位)
                (((long) buf[offset + 1] & 0xFF) << 8) |        // 字节 1
                (((long) buf[offset + 2] & 0xFF) << 16) |       // 字节 2
                (((long) buf[offset + 3] & 0xFF) << 24) |       // 字节 3
                (((long) buf[offset + 4] & 0xFF) << 32) |       // 字节 4
                (((long) buf[offset + 5] & 0xFF) << 40) |       // 字节 5
                (((long) buf[offset + 6] & 0xFF) << 48) |       // 字节 6
                (((long) buf[offset + 7] & 0xFF) << 56);        // 字节 7 (最高位)
    }


    /**
     * 将 assets 中的文件流式复制到内部存储
     * 使用 64KB 缓冲区，避免一次性加载大文件到内存
     */
    private static void copyAssetToFile(AssetManager am, String assetName, File outFile) throws IOException {
        try (InputStream is = am.open(assetName);
             BufferedInputStream bis = new BufferedInputStream(is);
             FileOutputStream fos = new FileOutputStream(outFile)) {
            byte[] buf = new byte[64 * 1024]; // 64KB 缓冲区
            int n;
            // 流式复制，避免 OOM
            while ((n = bis.read(buf)) != -1) {
                fos.write(buf, 0, n);
            }
        }
    }

    /**
     * Meta 类：存储模型元数据和解密参数
     * 包含块信息（blockSize、blockCount、blockOrder、blockLengths）和解密参数（mask、rotateBits）
     */
    private static class Meta {
        final int blockSize;
        final int blockCount;
        final int modelPlainLength;
        final int[] blockOrder;
        final int[] blockLengths;
        final int blocksLength;
        final byte mask; // 解密参数：XOR mask（单字节，1-255）
        final int rotateBits; // 解密参数：循环右移位数（1-7）

        Meta(int blockSize, int blockCount, int modelPlainLength, int[] blockOrder, int[] blockLengths, int blocksLength, byte mask, int rotateBits) {
            this.blockSize = blockSize;
            this.blockCount = blockCount;
            this.modelPlainLength = modelPlainLength;
            this.blockOrder = blockOrder;
            this.blockLengths = blockLengths;
            this.blocksLength = blocksLength;
            this.mask = mask;
            this.rotateBits = rotateBits;
        }
    }

    private static class HtrModel {
        final ByteBuffer shuffledBuffer;
        final Meta meta;

        HtrModel(ByteBuffer shuffledBuffer, Meta meta) {
            this.shuffledBuffer = shuffledBuffer;
            this.meta = meta;
        }
    }

    /**
     * HTR 模型缓存类
     * 冷启动时解码一次并缓存 DirectByteBuffer，后续处理直接复用，避免重复解密
     */
    static class HtrCache {
        static final HtrCache INSTANCE = new HtrCache(); // 单例
        private ByteBuffer buffer; // 缓存的乱序明文 DirectByteBuffer
        private Meta meta; // 缓存的元数据

        /**
         * 获取或加载模型
         * 如果已缓存则直接返回，否则加载并缓存
         */
        synchronized HtrModel getOrLoad(AssetManager am, File filesDir) throws Exception {
            if (buffer == null || meta == null) {
                // 缓存未命中，执行加载和解密
                Log.i(TAG, "[CACHE] 未命中，开始加载");
                HtrModel loaded = loadHtrModel(am, filesDir);      //调用进入
                buffer = loaded.shuffledBuffer;
                meta = loaded.meta;
                Log.i(TAG, "[CACHE] 加载完成，缓存乱序明文 len=" + buffer.capacity());
            } else {
                // 缓存命中，直接复用
                Log.i(TAG, "[CACHE] 命中缓存，直接复用乱序明文");
            }
            buffer.rewind(); // 重置缓冲区位置，确保 JNI 读取从头开始
            return new HtrModel(buffer, meta);
        }
    }

    /**
     * 将 DirectByteBuffer 的前 N 个字节转换为十六进制字符串预览
     * 用于日志输出，便于调试验证解密结果
     */
    private static String hexPreviewDirect(ByteBuffer buf, int take) {
        // 复制缓冲区，避免修改原缓冲区位置
        ByteBuffer dup = buf.duplicate();
        dup.rewind(); // 重置到开头
        int len = Math.min(take, dup.remaining()); // 取前 N 个字节
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) {
            // 每个字节转为两位十六进制
            sb.append(String.format(Locale.US, "%02X", dup.get()));
            if (i != len - 1) sb.append(" "); // 字节间用空格分隔
        }
        if (dup.remaining() > 0) sb.append(" ..."); // 如果还有剩余，添加省略号
        return sb.toString();
    }

    /**
     * 对单字节执行循环右移操作
     * 用于解密：生成脚本对每个字节循环左移，解密时需循环右移还原
     */
    private static int rotateRightByte(int value, int bits) {
        int b = bits & 7; // 确保 bits 在 0-7 范围内（字节只有 8 位）
        int v = value & 0xFF; // 确保值在 0-255 范围内
        // 循环右移：右移 b 位 | 左移 (8-b) 位，然后取低 8 位
        return ((v >>> b) | (v << (8 - b))) & 0xFF;
    }

    // 保存处理后的图片到应用内部存储的 Pictures 文件夹
    private String saveProcessedImage(Bitmap bitmap, Uri originalUri) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault());
            String fileName = "erase_" + sdf.format(new Date()) + ".png";
            
            File picturesDir = new File(getFilesDir(), "Pictures");
            if (!picturesDir.exists()) {
                picturesDir.mkdirs();
            }
            File outputFile = new File(picturesDir, fileName);
            
            FileOutputStream fos = new FileOutputStream(outputFile);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.close();
            
            return outputFile.getAbsolutePath();
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("保存图片失败");
            return null;
        }
    }
}