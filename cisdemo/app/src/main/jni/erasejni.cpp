#include <android/log.h>

#define LOG_TAG "JNI_DEBUG"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

#include <jni.h>
#include <string>
#include <opencv2/opencv.hpp>
#include "rknn_api.h"
#include <opencv2/core.hpp>
#include "rknn_matmul_api.h"
#include <utility>
#include <vector>
#include <thread>
#include <chrono>
#include <cstring>
#include <algorithm>
using namespace std::chrono;
using namespace cv;
using namespace std;

class block{
public:
    Mat img;
    int top,left;
    block(Mat src,int y,int x):img(std::move(src)),top(x),left(y){}
};
void resizeImage(Mat& image) {
    int target_width = 512;
    int target_height = 512;

    // 如果图像的高和宽都小于 512
    if (image.rows < 512 && image.cols < 512) {
        // 创建一个 512x512 的白色背景图
        Mat padded(target_height, target_width, image.type(), Scalar(255, 255, 255));
        // 将原始图像复制到白色背景中间
        image.copyTo(padded(Rect(0, 0, image.cols, image.rows)));
        image = padded;
    }
        // 如果只有高度小于 512
    else if (image.rows < 512) {
        // 创建一个 512x宽度的白色背景图
        Mat padded(target_height, image.cols, image.type(), Scalar(255, 255, 255));
        // 将原始图像复制到背景中
        image.copyTo(padded(Rect(0, 0, image.cols, image.rows)));
        image = padded;
    }
        // 如果只有宽度小于 512
    else if (image.cols < 512) {
        // 创建一个 高度x512 的白色背景图
        Mat padded(image.rows, target_width, image.type(), Scalar(255, 255, 255));
        // 将原始图像复制到背景中
        image.copyTo(padded(Rect(0, 0, image.cols, image.rows)));
        image = padded;
    }
}

void slice(Mat&image, vector<block>& images){
    int height=image.rows,width=image.cols;
    cout<<height<<"  "<<width<<endl;
    vector<int>top,left;

    for(int i=0;i<height;i+=512)
        top.push_back(i);
    if(height % 512 !=0 ){
        top.pop_back();
        top.push_back(height-512);
    }
    for(int i=0;i<width;i+=512)
        left.push_back(i);
    if(width % 512 !=0 ){
        left.pop_back();
        left.push_back(width-512);
    }

    for(auto const&y:top){
        for(auto const&x:left){
            //cout<<y<<"  "<<x<<endl;
            //rectangle(image, Point(x, y), Point(x + 512, y + 512), Scalar(0, 255, 0), 2);
            Rect roi(x, y, 512, 512);

            images.emplace_back(image(roi),y,x);

        }
    }

}


void processCHWData(void* buf, block& image, int width, int height, int channels) {
    int8_t* data = static_cast<int8_t*>(buf);
    const float scale = 0.020690f;
    const int zp = -13;
    std::cout << "rows: " << image.img.rows << ", cols: " << image.img.cols
              << ", channels: " << image.img.channels() << ", type: " << image.img.type() << std::endl;

    for (int y = 0; y < height; ++y) {
        for (int x = 0; x < width; ++x) {
            for (int c = 0; c < channels; ++c) {
                int index = c * height * width + y * width + x; // NCHW 格式
                int8_t qv = data[index];
                float val = (qv - zp) * scale; // 反量化到 0~1
                val = std::min(1.0f, std::max(0.0f, val));
                image.img.at<cv::Vec3b>(y, x)[c] = static_cast<uchar>(val * 255.0f + 0.5f);
            }
        }
    }
}


void initInputPtr(vector<block>&blocks,uchar**std_input){
    cout<<blocks.size()<<endl;
    int block_index=0;
    mutex mtx;
    unsigned int core_number=4;
    vector<thread>p_block_task;
    cout<<"start\n";

    for(unsigned int i=0;i<core_number;++i){
        p_block_task.emplace_back([&block_index,&mtx,&blocks,&std_input](){
            while(block_index<blocks.size()){
                mtx.lock();
                if(block_index>=blocks.size()){
                    mtx.unlock();
                    break;
                }
                auto&block=blocks[block_index];
                int now_index=block_index;
                block_index=block_index+1;
                mtx.unlock();
                std_input[now_index]=new uchar[512*512*3];
                int index=0;
                for(int ii=0;ii<512;++ii){
                    for(int jj=0;jj<512;++jj){
                        for(int kk=0;kk<3;++kk){
                            std_input[now_index][index++]=(uchar)block.img.at<Vec3b>(ii,jj)[kk];
                        }
                    }
                }


            }
        });
    }
    for (auto& t : p_block_task) {
        if (t.joinable()) {
            t.join();
        }
    }

    cout<<"init done\n";

}


/**
 * JNI 入口函数：图像擦除处理
 * 功能：接收乱序明文模型块，反排并整体反转后加载 RKNN 模型，对输入图像进行推理处理
 */
extern "C"
JNIEXPORT jbyteArray JNICALL
Java_com_bs_erase_EraseActivity_eraseImage(JNIEnv *env, jobject thiz, jbyteArray image_data, jobject shuffled_buffer, jintArray block_order, jintArray block_lengths, jint model_plain_length, jint block_size) {

    // ========== 步骤1：解码输入图像 ==========
    // 从 JNI 获取图像字节数组的指针（获取后需要 Release）
    jbyte *image_bytes = env->GetByteArrayElements(image_data, nullptr);
    // 获取数组长度
    jsize image_len = env->GetArrayLength(image_data);
    // 将 JNI 字节数组转换为 OpenCV 的 uchar vector
    vector<uchar> buffer(image_bytes, image_bytes + image_len);
    // 使用 OpenCV 解码 PNG 图像（IMREAD_COLOR 表示读取为彩色图像）
    Mat image = imdecode(buffer, IMREAD_COLOR);

    LOGI("Image size: %dx%dx%d", image.cols, image.rows, image.channels());

    // 检查图像是否成功解码
    if (image.empty()) {
        // 解码失败，释放资源并返回
        env->ReleaseByteArrayElements(image_data, image_bytes, 0);
        return nullptr;
    }

    // ========== 步骤2：准备模型明文（反排乱序块） ==========
    // 用于存储最终还原的模型明文（原始模型字节）
    std::vector<uint8_t> model_plain;
    // Lambda 函数：清零并释放模型明文缓冲区（安全清理敏感数据）
    auto zero_model = [&model_plain]() {
        std::fill(model_plain.begin(), model_plain.end(), 0); // 用 0 填充所有字节
        model_plain.clear(); // 清空 vector
        model_plain.shrink_to_fit(); // 释放内存
    };

    // 从 DirectByteBuffer 获取乱序明文块的直接内存指针（java解密出的未重排的乱序明文块）
    uint8_t* shuffled_ptr = static_cast<uint8_t*>(env->GetDirectBufferAddress(shuffled_buffer));
    // 获取 DirectByteBuffer 的容量（总字节数）
    jlong shuffled_capacity = env->GetDirectBufferCapacity(shuffled_buffer);
    // 校验 DirectByteBuffer 是否有效
    if (shuffled_ptr == nullptr || shuffled_capacity <= 0) {
        LOGE("Invalid shuffled buffer");
        env->ReleaseByteArrayElements(image_data, image_bytes, 0);
        zero_model();
        return nullptr;
    }
    
    LOGI("[MODEL] 乱序缓冲容量=%lld 明文长度=%d 块大小=%d", (long long)shuffled_capacity, model_plain_length, block_size);

    // ========== 步骤2：反排乱序块，还原原始模型顺序 ==========
    // Java 层传入的是乱序明文块（文件中的顺序），需要按 block_order 重排
    jsize order_len = env->GetArrayLength(block_order);
    jsize len_len = env->GetArrayLength(block_lengths);
    // 校验两个数组长度必须一致
    if (order_len != len_len) {
        LOGE("block_order length != block_lengths length");
        env->ReleaseByteArrayElements(image_data, image_bytes, 0);
        zero_model();
        return nullptr;
    }
    // 从 JNI 数组复制到 C++ vector
    std::vector<int> order(order_len);
    std::vector<int> lengths(len_len);
    env->GetIntArrayRegion(block_order, 0, order_len, order.data());
    env->GetIntArrayRegion(block_lengths, 0, len_len, lengths.data());
    LOGI("[MODEL] block_order 长度=%d", order_len);

    // 分配最终模型进入目标缓冲区（原始模型大小）
    model_plain.resize(static_cast<size_t>(model_plain_length));
    size_t src_offset = 0; // 源缓冲区（乱序）的当前偏移
    // 遍历每个块，按 block_order 重排
    for (int i = 0; i < order_len; ++i) {
        size_t len = static_cast<size_t>(lengths[i]); // 当前块的实际长度
        // 计算目标位置：原始模型中第 order[i] 个块的起始位置
        size_t dst_offset = static_cast<size_t>(order[i]) * static_cast<size_t>(block_size);
        // 边界检查：目标位置不能超出模型大小
        if (dst_offset >= model_plain.size()) {
            LOGE("dst_offset overflow idx=%d dst=%zu size=%zu", i, dst_offset, model_plain.size());
            continue;
        }
        // 计算实际复制长度（最后一块可能不足 block_size）
        size_t copy_len = std::min(len, model_plain.size() - dst_offset);
        // 边界检查：源偏移不能超出乱序缓冲区大小
        if (src_offset + copy_len > static_cast<size_t>(shuffled_capacity)) {
            LOGE("src overflow idx=%d", i);
            break;
        }
        // 从乱序缓冲区复制到正确位置
        memcpy(model_plain.data() + dst_offset, shuffled_ptr + src_offset, copy_len);
        src_offset += len; // 更新源偏移（使用实际长度，不是 block_size）
    }

    // ========== 步骤3：整体反转，还原生成脚本的 reverse 操作 ==========
    // 生成脚本在加密前对原始模型做了整体 reverse（raw[::-1]），这里需要反向还原
    std::reverse(model_plain.begin(), model_plain.begin() + model_plain_length);

    rknn_context ctx1, ctx2;
    int ret;

    auto hex_preview = [](const uint8_t* buf, size_t len, size_t take) {
        size_t n = std::min(len, take);
        std::string out;
        char tmp[4];
        for (size_t i = 0; i < n; ++i) {
            snprintf(tmp, sizeof(tmp), "%02X", buf[i]);
            out += tmp;
            if (i + 1 != n) out += " ";
        }
        if (len > n) out += " ...";
        return out;
    };
    LOGI("[MODEL] 明文头部预览=%s", hex_preview(model_plain.data(), model_plain.size(), 8).c_str());
    LOGI("rknn_init 使用模型字节数=%d", model_plain_length);
    if ((ret = rknn_init(&ctx1, model_plain.data(), model_plain_length, 0, nullptr)) < 0 ||     //模型被消费
        (ret = rknn_init(&ctx2, model_plain.data(), model_plain_length, 0, nullptr)) < 0) {
        LOGE("Model init error");
        env->ReleaseByteArrayElements(image_data, image_bytes, 0);
        zero_model();           // 执行生命周期收尾
        return nullptr;
    }

    // 设置 NPU 核心
    if ((ret = rknn_set_core_mask(ctx1, RKNN_NPU_CORE_0)) < 0 ||
        (ret = rknn_set_core_mask(ctx2, RKNN_NPU_CORE_1)) < 0) {
        LOGE("NPU core set error");
        env->ReleaseByteArrayElements(image_data, image_bytes, 0);
        zero_model();
        return nullptr;
    }

    // 3. 查询模型输入输出属性
    rknn_input_output_num io_num;
    if ((ret = rknn_query(ctx1, RKNN_QUERY_IN_OUT_NUM, &io_num, sizeof(io_num))) < 0) {
        LOGE("Failed to get model I/O count");
        env->ReleaseByteArrayElements(image_data, image_bytes, 0);
        zero_model();
        return nullptr;
    }

    LOGI("Model input tensors: %d, output tensors: %d", io_num.n_input, io_num.n_output);

    // 获取输入张量属性
    rknn_tensor_attr input_attrs[io_num.n_input];
    memset(input_attrs, 0, sizeof(input_attrs));

    for (int i = 0; i < io_num.n_input; i++) {
        input_attrs[i].index = i;
        if ((ret = rknn_query(ctx1, RKNN_QUERY_INPUT_ATTR, &input_attrs[i], sizeof(rknn_tensor_attr))) < 0) {
            LOGE("Failed to get input tensor %d", i);
            env->ReleaseByteArrayElements(image_data, image_bytes, 0);
            zero_model();
            return nullptr;
        }
        LOGI("Input %d: fmt=%d, dims=[%d, %d, %d, %d]", i, input_attrs[i].fmt,
             input_attrs[i].dims[0], input_attrs[i].dims[1],
             input_attrs[i].dims[2], input_attrs[i].dims[3]);
    }

    // 4. 处理图像
    resizeImage(image);
    vector<block> images;
    slice(image, images);
    LOGI("Image sliced into %d blocks", (int)images.size());

    uchar **std_input = new uchar*[images.size()];
    initInputPtr(images, std_input);

    // 5. 准备输入
    const int channel = (input_attrs[0].fmt == RKNN_TENSOR_NCHW) ? input_attrs[0].dims[1] : input_attrs[0].dims[3];
    const int height  = (input_attrs[0].fmt == RKNN_TENSOR_NCHW) ? input_attrs[0].dims[2] : input_attrs[0].dims[1];
    const int width   = (input_attrs[0].fmt == RKNN_TENSOR_NCHW) ? input_attrs[0].dims[3] : input_attrs[0].dims[2];

    LOGI("Model input shape: %dx%dx%d", width, height, channel);

    rknn_input inputs[2][1] = {{{0}}};
    for (auto &input : inputs) {
        input[0].index = 0;
        input[0].type = RKNN_TENSOR_UINT8;
        input[0].size = width * height * channel;
        input[0].fmt = RKNN_TENSOR_NHWC;
    }

    // 6. 推理
    int index = 0;
    mutex mtx;
    vector<thread> infer_threads;

    auto inference_task = [&](rknn_context ctx, rknn_input* input) {
        while (true) {
            mtx.lock();
            if (index >= images.size()) {
                mtx.unlock();
                break;
            }
            int now_index = index++;
            mtx.unlock();
            LOGI("Processing block %d/%d", now_index + 1, (int)images.size());

            input->buf = std_input[now_index];
            rknn_inputs_set(ctx, 1, input);

            if (rknn_run(ctx, nullptr) < 0) {
                LOGE("Inference error at index %d", now_index);
                break;
            }

            rknn_output outputs[1];
            outputs[0].want_float = 0;
            LOGI("Fetching output for index %d", now_index);

            if (rknn_outputs_get(ctx, 1, outputs, nullptr) >= 0) {
                LOGI("Processing output buffer at index %d", now_index);
                processCHWData(outputs[0].buf, images[now_index], 512, 512, 3);
                rknn_outputs_release(ctx, 1, outputs);
            }
        }
    };

    infer_threads.emplace_back(inference_task, ctx1, &inputs[0][0]);
    infer_threads.emplace_back(inference_task, ctx2, &inputs[1][0]);

    for (auto &t : infer_threads) {
        if (t.joinable()) t.join();
    }

    cv::Mat erase(image.rows, image.cols, CV_8UC3, cv::Scalar(255, 255, 255));

    for (const auto& b : images) {
        Rect roi(b.top, b.left, 512, 512);
        b.img.copyTo(erase(roi));
    }

    vector<uchar> output_buffer;
    imencode(".png", erase, output_buffer);

    jbyteArray result = env->NewByteArray(output_buffer.size());
    env->SetByteArrayRegion(result, 0, output_buffer.size(), reinterpret_cast<jbyte*>(output_buffer.data()));

    env->ReleaseByteArrayElements(image_data, image_bytes, 0);
    delete[] std_input;
    rknn_destroy(ctx1);
    rknn_destroy(ctx2);
    zero_model();

    LOGI("Final output size: %dx%dx%d", erase.cols, erase.rows, erase.channels());
    return result;
}
