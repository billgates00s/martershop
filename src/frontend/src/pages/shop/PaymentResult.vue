<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { MyApp } from '../../app/MyApp';

const route = useRoute();
const router = useRouter();
const status = ref('');
const orderId = ref('');
const billId = ref('');

onMounted(async () => {
    status.value = route.query.status as string;
    orderId.value = (route.query.orderId as string)?.split('_')[0] || '';
    
    // Lấy billId và customerName từ sessionStorage (được lưu trước khi chuyển hướng VNPay)
    const storedBillId = sessionStorage.getItem('pendingBillId');
    const storedName = sessionStorage.getItem('pendingCustomerName');
    if (storedBillId) {
        billId.value = storedBillId;
        sessionStorage.removeItem('pendingBillId');
    }
    if (storedName) {
        sessionStorage.removeItem('pendingCustomerName');
    }
    
    // Refresh cart count
    await MyApp.getInstance().authenticate();
    await MyApp.getInstance().updateCartCount();
    
    // Tự động redirect về trang xác nhận đặt hàng nếu thành công
    if (status.value === 'success' && billId.value) {
        setTimeout(() => {
            router.push({ path: '/order-success', query: { billId: billId.value, name: storedName || '' } });
        }, 1500);
    }
});

const goHome = () => router.push('/');
const goToInvoice = () => {
    if (billId.value) {
        router.push({ path: '/order-success', query: { billId: billId.value } });
    } else {
        router.push('/profile?tab=orders');
    }
};
</script>

<template>
    <div class="result-page container py-5 mt-5">
        <div class="row justify-content-center">
            <div class="col-md-6">
                <div class="card border-0 shadow-lg rounded-4 p-5 text-center">
                    <div v-if="status === 'success'">
                        <div class="icon-box success mb-4">
                            <i class="fas fa-check-circle fa-5x text-success"></i>
                        </div>
                        <h2 class="fw-bold text-success mb-3">Thanh toán thành công!</h2>
                        <p class="text-muted mb-2">Cảm ơn bạn đã mua sắm. Đơn hàng <strong>#{{ orderId }}</strong> đang được xử lý.</p>
                        <p v-if="billId" class="text-muted small mb-4"><i class="fas fa-spinner fa-spin me-1"></i> Đang chuyển về trang hóa đơn...</p>
                        <div class="d-grid gap-3">
                            <button @click="goToInvoice" class="btn btn-success py-3 fw-bold rounded-3 shadow-sm">XEM HÓA ĐƠN</button>
                            <button @click="goHome" class="btn btn-outline-secondary py-3 fw-bold rounded-3">TIẾP TỤC MUA SẮM</button>
                        </div>
                    </div>

                    <div v-else-if="status === 'failed'">
                        <div class="icon-box error mb-4">
                            <i class="fas fa-times-circle fa-5x text-danger"></i>
                        </div>
                        <h2 class="fw-bold text-danger mb-3">Thanh toán thất bại</h2>
                        <p class="text-muted mb-4">Giao dịch không thành công hoặc đã bị hủy. Vui lòng thử lại hoặc chọn phương thức thanh toán khác.</p>
                        <div class="d-grid gap-3">
                            <button @click="router.push('/order')" class="btn btn-danger py-3 fw-bold rounded-3 shadow-sm">THỬ LẠI</button>
                            <button @click="goHome" class="btn btn-outline-secondary py-3 fw-bold rounded-3">VỀ TRANG CHỦ</button>
                        </div>
                    </div>

                    <div v-else>
                        <div class="icon-box warning mb-4">
                            <i class="fas fa-exclamation-triangle fa-5x text-warning"></i>
                        </div>
                        <h2 class="fw-bold text-warning mb-3">Có lỗi xảy ra</h2>
                        <p class="text-muted mb-4">Không thể xác minh thông tin thanh toán. Vui lòng liên hệ bộ phận hỗ trợ.</p>
                        <button @click="goHome" class="btn btn-warning py-3 fw-bold rounded-3 w-100">QUAY LẠI TRANG CHỦ</button>
                    </div>
                </div>
            </div>
        </div>
    </div>
</template>

<style scoped>
.result-page {
    min-height: 70vh;
}
.card {
    transition: transform 0.3s;
}
.card:hover {
    transform: translateY(-5px);
}
.icon-box {
    animation: scaleIn 0.5s cubic-bezier(0.175, 0.885, 0.32, 1.275);
}
@keyframes scaleIn {
    from { transform: scale(0); }
    to { transform: scale(1); }
}
</style>
