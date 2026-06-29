<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import axios from 'axios';
import Helper from '../../helper/helper';
import { MyApp } from '../../app/MyApp';
import Swal from 'sweetalert2';

const route = useRoute();
const router = useRouter();

const billId = ref('');
const customerName = ref('');
const billData = ref<any>(null);
const orderItems = ref<any[]>([]);
const isLoading = ref(true);
const cancelling = ref(false);

onMounted(async () => {
    await MyApp.getInstance().authenticate();
    await MyApp.getInstance().updateCartCount();

    billId.value = route.query.billId as string || '';
    customerName.value = route.query.name as string || '';

    if (!billId.value) {
        isLoading.value = false;
        return;
    }

    try {
        const res = await axios.get('http://localhost:8081/bill/list', {
            params: { page: 0, size: 1, search: billId.value }
        });
        const list = res.data?.content || [];
        if (list.length > 0) {
            billData.value = list[0];
            if (!customerName.value) {
                customerName.value = billData.value?.orderbill?.customerName || '';
            }
            const orderId = billData.value?.orderbill?.id;
            if (orderId) {
                const detailRes = await axios.get(`http://localhost:8081/order/admin/detail/${orderId}`);
                orderItems.value = detailRes.data || [];
            }
        }
    } catch (err) {
        console.error('Lỗi tải đơn hàng:', err);
    } finally {
        isLoading.value = false;
    }
});

const goToInvoice = () => router.push(`/order-invoice/${billId.value}`);
const goToOrders = () => router.push('/profile?tab=orders');
const goHome = () => router.push('/');

const cancelOrder = async () => {
    if (!billData.value?.orderbill?.id) return;
    
    const result = await Swal.fire({
        title: 'Xác nhận hủy đơn hàng?',
        text: 'Bạn có chắc chắn muốn hủy đơn hàng này?',
        icon: 'warning',
        showCancelButton: true,
        confirmButtonColor: '#dc3545',
        cancelButtonColor: '#007bff',
        confirmButtonText: 'Hủy đơn',
        cancelButtonText: 'Quay lại',
        reverseButtons: true
    });

    if (!result.isConfirmed) return;

    cancelling.value = true;
    try {
        await axios.delete(`http://localhost:8081/order/admin/delete/${billData.value.orderbill.id}`);
        await Swal.fire({
            title: 'Đã hủy!',
            text: 'Đơn hàng của bạn đã được hủy thành công.',
            icon: 'success',
            confirmButtonColor: '#6f42c1',
            confirmButtonText: 'OK'
        });
        router.push('/');
    } catch (err) {
        Swal.fire({
            title: 'Lỗi!',
            text: 'Không thể hủy đơn hàng. Vui lòng liên hệ hỗ trợ.',
            icon: 'error'
        });
    } finally {
        cancelling.value = false;
    }
};
</script>

<template>
    <div class="order-success-page">
        <!-- Success Banner -->
        <div class="success-banner">
            <div class="container">
                <div class="d-flex align-items-center gap-3">
                    <div class="success-icon-wrap">
                        <i class="fas fa-check-circle"></i>
                    </div>
                    <div>
                        <h2 class="success-title">Đã Đặt Hàng Thành Công!</h2>
                        <p class="success-sub m-0">
                            Cảm ơn bạn, <strong>{{ customerName || 'Quý khách' }}</strong>, đã cho HcShop cơ hội phục vụ bạn.
                        </p>
                    </div>
                </div>
            </div>
        </div>

        <div class="container py-5">
            <div v-if="isLoading" class="text-center py-5">
                <div class="spinner-border text-success" role="status"></div>
                <p class="mt-3 text-muted">Đang tải thông tin đơn hàng...</p>
            </div>

            <div v-else class="row g-4 justify-content-center">
                <!-- Order Card -->
                <div class="col-lg-8">
                    <div class="order-card" v-if="billData">
                        <div class="order-card-header">
                            <div>
                                <div class="order-code">Đơn hàng: <span>{{ billData?.orderbill?.id ? '0BB' + String(billData.orderbill.id).padStart(5, '0') : '#' + billId }}</span></div>
                                <div class="order-date text-muted small mt-1">
                                    <i class="fas fa-calendar-alt me-1"></i>
                                    {{ Helper.DateFormat(billData?.createDate) }}
                                </div>
                            </div>
                            <div class="order-actions">
                                <button class="btn-action btn-manage" @click="goToOrders">
                                    <i class="fas fa-list-alt me-1"></i> Quản lý đơn hàng
                                </button>
                                <button class="btn-action btn-invoice" @click="goToInvoice">
                                    <i class="fas fa-file-invoice me-1"></i> Xuất hóa đơn
                                </button>
                                <button class="btn-action btn-cancel" @click="cancelOrder" :disabled="cancelling">
                                    <i class="fas fa-times me-1"></i> {{ cancelling ? 'Đang hủy...' : 'Hủy' }}
                                </button>
                            </div>
                        </div>

                        <!-- Info Grid -->
                        <div class="info-grid">
                            <div class="info-item">
                                <div class="info-label"><i class="fas fa-user-circle me-1 text-success"></i> Tên Khách hàng</div>
                                <div class="info-value">{{ billData?.orderbill?.customerName || '---' }}</div>
                            </div>
                            <div class="info-item">
                                <div class="info-label"><i class="fas fa-phone me-1 text-success"></i> Số điện thoại</div>
                                <div class="info-value">{{ billData?.orderbill?.phone || '---' }}</div>
                            </div>
                            <div class="info-item">
                                <div class="info-label"><i class="fas fa-envelope me-1 text-success"></i> Email</div>
                                <div class="info-value">{{ billData?.orderbill?.email || '---' }}</div>
                            </div>
                            <div class="info-item">
                                <div class="info-label"><i class="fas fa-map-marker-alt me-1 text-success"></i> Địa chỉ giao hàng</div>
                                <div class="info-value">{{ billData?.orderbill?.addressO || '---' }}</div>
                            </div>
                            <div class="info-item">
                                <div class="info-label"><i class="fas fa-money-bill-wave me-1 text-success"></i> Tổng</div>
                                <div class="info-value total-value">{{ Helper.ToMoney(billData?.totalMoneyaftersaleoff) }}</div>
                            </div>
                            <div class="info-item">
                                <div class="info-label"><i class="fas fa-wallet me-1 text-success"></i> Phương thức thanh toán</div>
                                <div class="info-value">{{ billData?.orderbill?.methodofPayment?.name_mop || '---' }}</div>
                            </div>
                            <div class="info-item">
                                <div class="info-label"><i class="fas fa-truck me-1 text-success"></i> Phương thức giao nhận</div>
                                <div class="info-value">{{ billData?.orderbill?.shipMethod?.nameSM || 'Giao tận nơi' }}</div>
                            </div>
                            <div class="info-item">
                                <div class="info-label"><i class="fas fa-shipping-fast me-1 text-success"></i> Dịch vụ vận chuyển</div>
                                <div class="info-value">Standard Delivery</div>
                            </div>
                        </div>

                        <!-- Products -->
                        <div v-if="orderItems.length > 0" class="products-section">
                            <div class="product-table-header">
                                <div class="col-name">Sản phẩm</div>
                                <div class="col-qty text-center">SL</div>
                                <div class="col-price text-end">Giá</div>
                            </div>
                            <div class="product-list">
                                <div v-for="(item, idx) in orderItems" :key="idx" class="product-item-row">
                                    <div class="col-name">
                                        <div class="product-name">{{ item.product?.name || 'Sản phẩm đã bị xóa' }}</div>
                                        <div class="product-attrs" v-if="item.color || item.dimensions || item.material">
                                            <span v-if="item.color" class="attr-tag">{{ item.color.nameColor }}</span>
                                            <span v-if="item.dimensions" class="attr-tag">{{ item.dimensions.nameD }}</span>
                                            <span v-if="item.material" class="attr-tag">{{ item.material.nameMaterial }}</span>
                                        </div>
                                    </div>
                                    <div class="col-qty text-center">{{ item.amount }}</div>
                                    <div class="col-price text-end">{{ Helper.ToMoney(item.price * item.amount) }}</div>
                                </div>
                            </div>
                            
                            <!-- Summary Container -->
                            <div class="order-summary-container">
                                <div class="summary-row">
                                    <span class="summary-label">Tạm tính:</span>
                                    <span class="summary-value">{{ Helper.ToMoney(billData?.totalMoney) }}</span>
                                </div>
                                <div class="summary-row discount-row" v-if="billData?.discount > 0">
                                    <span class="summary-label">Giảm giá:</span>
                                    <span class="summary-value">-{{ Helper.ToMoney(billData?.discount) }}</span>
                                </div>
                                <div class="summary-row total-row">
                                    <span class="summary-label">Tổng cộng:</span>
                                    <span class="summary-value">{{ Helper.ToMoney(billData?.totalMoneyaftersaleoff) }}</span>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- No Bill -->
                    <div v-else class="text-center py-5">
                        <i class="fas fa-exclamation-circle fa-3x text-warning mb-3"></i>
                        <h5>Không tìm thấy thông tin đơn hàng</h5>
                        <button @click="goHome" class="btn btn-outline-secondary mt-3">Về trang chủ</button>
                    </div>

                    <!-- Bottom actions -->
                    <div class="bottom-actions">
                        <button class="btn-bottom btn-continue" @click="goHome">
                            <i class="fas fa-shopping-bag me-2"></i> Tiếp tục mua sắm
                        </button>
                        <button class="btn-bottom btn-pdf" @click="goToInvoice" v-if="billId">
                            <i class="fas fa-file-pdf me-2"></i> Tải file PDF
                        </button>
                    </div>
                </div>

                <!-- Right Sidebar: Order Steps -->
                <div class="col-lg-4">
                    <div class="steps-card">
                        <div class="steps-title">Trạng thái đơn hàng</div>
                        <div class="steps">
                            <div class="step active">
                                <div class="step-icon"><i class="fas fa-check"></i></div>
                                <div class="step-content">
                                    <div class="step-name">Đặt hàng thành công</div>
                                    <div class="step-desc">Đơn hàng đã được ghi nhận</div>
                                </div>
                            </div>
                            <div class="step-line"></div>
                            <div class="step pending">
                                <div class="step-icon"><i class="fas fa-box"></i></div>
                                <div class="step-content">
                                    <div class="step-name">Đang xử lý</div>
                                    <div class="step-desc">Đơn hàng đang được chuẩn bị</div>
                                </div>
                            </div>
                            <div class="step-line"></div>
                            <div class="step pending">
                                <div class="step-icon"><i class="fas fa-truck"></i></div>
                                <div class="step-content">
                                    <div class="step-name">Đang giao hàng</div>
                                    <div class="step-desc">Hàng đang trên đường đến bạn</div>
                                </div>
                            </div>
                            <div class="step-line"></div>
                            <div class="step pending">
                                <div class="step-icon"><i class="fas fa-home"></i></div>
                                <div class="step-content">
                                    <div class="step-name">Đã nhận hàng</div>
                                    <div class="step-desc">Giao hàng thành công</div>
                                </div>
                            </div>
                        </div>
                    </div>

                    <div class="support-card mt-3">
                        <div class="support-title"><i class="fas fa-headset me-2"></i> Hỗ trợ đơn hàng</div>
                        <p class="support-desc">Bạn cần hỗ trợ về đơn hàng? Liên hệ ngay với chúng tôi.</p>
                        <div class="support-contacts">
                            <div><i class="fas fa-phone me-2 text-success"></i> <strong>1900 8089</strong></div>
                            <div class="mt-1"><i class="fas fa-envelope me-2 text-success"></i> support@hcshop.com</div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</template>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap');

.order-success-page {
    font-family: 'Inter', system-ui, sans-serif;
    background: #f0fdf4;
    min-height: 100vh;
}

/* ── Success Banner ── */
.success-banner {
    background: linear-gradient(135deg, #15803d 0%, #22c55e 100%);
    padding: 28px 0;
    box-shadow: 0 4px 20px rgba(34, 197, 94, 0.3);
}
.success-icon-wrap {
    width: 56px;
    height: 56px;
    background: rgba(255,255,255,0.2);
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    animation: bounceIn 0.6s cubic-bezier(0.175, 0.885, 0.32, 1.275);
}
.success-icon-wrap i {
    font-size: 2rem;
    color: white;
}
.success-title {
    font-size: 1.6rem;
    font-weight: 800;
    color: white;
    margin: 0 0 4px 0;
    letter-spacing: -0.5px;
}
.success-sub {
    color: rgba(255,255,255,0.88);
    font-size: 1rem;
}

/* ── Order Card ── */
.order-card {
    background: white;
    border-radius: 16px;
    border: 1px solid #dcfce7;
    box-shadow: 0 4px 24px rgba(0,0,0,0.06);
    overflow: hidden;
}
.order-card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 20px 24px;
    background: #f0fdf4;
    border-bottom: 1px solid #dcfce7;
    flex-wrap: wrap;
    gap: 12px;
}
.order-code {
    font-size: 1.1rem;
    font-weight: 700;
    color: #1e293b;
}
.order-code span {
    color: #16a34a;
}
.order-actions {
    display: flex;
    gap: 8px;
    flex-wrap: wrap;
}
.btn-action {
    padding: 8px 16px;
    border-radius: 8px;
    font-size: 0.82rem;
    font-weight: 600;
    cursor: pointer;
    border: none;
    transition: all 0.2s;
    display: inline-flex;
    align-items: center;
}
.btn-manage {
    background: #16a34a;
    color: white;
}
.btn-manage:hover { background: #15803d; transform: translateY(-1px); }
.btn-invoice {
    background: #22c55e;
    color: white;
}
.btn-invoice:hover { background: #16a34a; transform: translateY(-1px); }
.btn-cancel {
    background: #f1f5f9;
    color: #64748b;
    border: 1px solid #e2e8f0;
}
.btn-cancel:hover { background: #fee2e2; color: #dc2626; border-color: #fca5a5; }
.btn-cancel:disabled { opacity: 0.6; cursor: not-allowed; }

/* Info Grid */
.info-grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 0;
    padding: 0;
}
.info-item {
    padding: 14px 24px;
    border-bottom: 1px solid #f1f5f9;
    border-right: 1px solid #f1f5f9;
}
.info-item:nth-child(even) { border-right: none; }
.info-label {
    font-size: 0.78rem;
    font-weight: 600;
    color: #94a3b8;
    text-transform: uppercase;
    letter-spacing: 0.5px;
    margin-bottom: 4px;
}
.info-value {
    font-size: 0.93rem;
    color: #1e293b;
    font-weight: 500;
}
.total-value {
    font-size: 1.1rem;
    font-weight: 800;
    color: #dc2626;
}

/* Products Section */
.products-section {
    padding: 24px;
    border-top: 1px solid #f1f5f9;
}
.product-table-header {
    display: flex;
    padding-bottom: 15px;
    border-bottom: 1px solid #f1f5f9;
    font-weight: 700;
    color: #1e293b;
    font-size: 0.95rem;
}
.product-item-row {
    display: flex;
    align-items: center;
    padding: 15px 0;
    border-bottom: 1px solid #f8fafc;
}
.col-name { flex: 1; }
.col-qty { width: 80px; }
.col-price { width: 120px; }

.product-name { font-weight: 500; font-size: 0.93rem; color: #334155; }
.product-attrs { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 4px; }
.attr-tag {
    font-size: 0.72rem;
    color: #94a3b8;
}

/* Order Summary */
.order-summary-container {
    margin-top: 25px;
    display: flex;
    flex-direction: column;
    align-items: flex-end;
    gap: 12px;
}
.summary-row {
    display: flex;
    justify-content: flex-end;
    width: 300px;
}
.summary-label {
    flex: 1;
    text-align: right;
    padding-right: 40px;
    color: #1e293b;
    font-weight: 600;
    font-size: 1rem;
}
.summary-value {
    width: 120px;
    text-align: right;
    font-weight: 500;
    font-size: 1rem;
    color: #1e293b;
}
.discount-row .summary-value {
    color: #dc2626;
}
.total-row {
    margin-top: 10px;
    border-top: none;
    padding-top: 0;
}
.total-row .summary-label {
    font-size: 1.25rem;
    font-weight: 800;
    color: #1e293b;
}
.total-row .summary-value {
    font-size: 1.25rem;
    font-weight: 800;
    color: #16a34a;
}

/* Bottom Actions */
.bottom-actions {
    display: flex;
    gap: 12px;
    margin-top: 20px;
    flex-wrap: wrap;
}
.btn-bottom {
    flex: 1;
    padding: 14px;
    border-radius: 10px;
    border: none;
    font-size: 0.95rem;
    font-weight: 700;
    cursor: pointer;
    transition: all 0.2s;
    display: flex;
    align-items: center;
    justify-content: center;
}
.btn-continue {
    background: #f1f5f9;
    color: #334155;
    border: 1px solid #e2e8f0;
}
.btn-continue:hover { background: #e2e8f0; }
.btn-pdf {
    background: linear-gradient(135deg, #16a34a, #22c55e);
    color: white;
    box-shadow: 0 4px 12px rgba(34, 197, 94, 0.35);
}
.btn-pdf:hover { transform: translateY(-2px); box-shadow: 0 6px 18px rgba(34, 197, 94, 0.4); }

/* Steps Card */
.steps-card {
    background: white;
    border-radius: 16px;
    padding: 24px;
    border: 1px solid #dcfce7;
    box-shadow: 0 2px 12px rgba(0,0,0,0.05);
}
.steps-title {
    font-weight: 700;
    color: #1e293b;
    margin-bottom: 24px;
    font-size: 1rem;
    border-bottom: 2px solid #dcfce7;
    padding-bottom: 12px;
}
.steps { display: flex; flex-direction: column; }
.step {
    display: flex;
    align-items: flex-start;
    gap: 14px;
}
.step-icon {
    width: 36px;
    height: 36px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    font-size: 0.85rem;
    font-weight: 700;
}
.step.active .step-icon {
    background: #16a34a;
    color: white;
    box-shadow: 0 0 0 4px #dcfce7;
}
.step.pending .step-icon {
    background: #f1f5f9;
    color: #94a3b8;
    border: 2px solid #e2e8f0;
}
.step-name {
    font-weight: 600;
    font-size: 0.88rem;
    color: #1e293b;
}
.step.pending .step-name { color: #94a3b8; }
.step-desc {
    font-size: 0.78rem;
    color: #94a3b8;
    margin-top: 2px;
}
.step-line {
    width: 2px;
    height: 28px;
    background: #e2e8f0;
    margin-left: 17px;
}

/* Support Card */
.support-card {
    background: white;
    border-radius: 16px;
    padding: 20px 24px;
    border: 1px solid #dcfce7;
}
.support-title {
    font-weight: 700;
    color: #15803d;
    margin-bottom: 8px;
    font-size: 0.95rem;
}
.support-desc {
    font-size: 0.83rem;
    color: #64748b;
    margin-bottom: 12px;
}
.support-contacts { font-size: 0.88rem; color: #334155; }

@keyframes bounceIn {
    from { transform: scale(0); opacity: 0; }
    60% { transform: scale(1.1); }
    to { transform: scale(1); opacity: 1; }
}

@media (max-width: 576px) {
    .info-grid { grid-template-columns: 1fr; }
    .info-item { border-right: none; }
    .order-card-header { flex-direction: column; }
    .order-actions { width: 100%; }
    .btn-action { flex: 1; justify-content: center; }
}
</style>
