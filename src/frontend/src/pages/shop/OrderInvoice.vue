<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import axios from 'axios';
import html2pdf from 'html2pdf.js';
import Helper from '../../helper/helper';
import { state, MyApp } from '../../app/MyApp';

const route = useRoute();
const router = useRouter();
const billId = ref('');
const printBillData = ref<any>(null);
const printOrderItems = ref<any[]>([]);
const isPrinting = ref(false);
const invoiceRef = ref<HTMLElement | null>(null);
const isLoading = ref(true);
const notFound = ref(false);

onMounted(async () => {
    billId.value = route.params.id as string;
    
    try {
        await MyApp.getInstance().authenticate(); // Tải trạng thái đăng nhập
        
        if (!state.isAuthenticated) {
            // Lưu lại đường dẫn hiện tại để quay lại sau khi login
            router.push({ path: '/auth/signin', query: { redirect: route.fullPath } });
            return;
        }

        // Gọi API lấy hóa đơn
        const res = await axios.get(`http://localhost:8081/bill/list`, {
            params: { page: 0, size: 1, search: billId.value }
        });
        
        const billList = res.data?.content || [];
        if (billList.length > 0) {
            const tempBill = billList[0];
            const orderId = tempBill.orderbill?.id;
            
            if (orderId) {
                // Tải chi tiết sản phẩm
                const detailRes = await axios.get(`http://localhost:8081/order/admin/detail/${orderId}`);
                printOrderItems.value = detailRes.data || [];
            }
            
            printBillData.value = tempBill;
            
            // Xử lý tự động tải PDF nếu có parameter "download=true"
            if (route.query.download === 'true') {
                setTimeout(() => {
                    downloadPDF();
                }, 1000);
            }
        } else {
            notFound.value = true;
        }
    } catch (err) {
        console.error("Lỗi:", err);
        notFound.value = true;
    } finally {
        isLoading.value = false;
    }
});

const downloadPDF = async () => {
    if (!invoiceRef.value || isPrinting.value) return;
    isPrinting.value = true;
    const opt = {
        margin: 10,
        filename: `HoaDon_${printBillData.value?.id || 'HD'}.pdf`,
        image: { type: 'jpeg' as const, quality: 0.98 },
        html2canvas: { scale: 2, useCORS: true },
        jsPDF: { unit: 'mm', format: 'a4', orientation: 'portrait' as const }
    };
    try {
        await html2pdf().from(invoiceRef.value).set(opt).save();
    } finally {
        isPrinting.value = false;
    }
};

const printInvoice = () => {
    let printContents = invoiceRef.value?.innerHTML;
    if (!printContents) return;
    
    let stylesHtml = '';
    for (const node of [...document.querySelectorAll('link[rel="stylesheet"], style')]) {
        stylesHtml += node.outerHTML;
    }
    
    const printWindow = window.open('', '', 'width=900,height=600');
    if (!printWindow) return;
    printWindow.document.write(`
        <html>
        <head>
            <title>In Hóa Đơn</title>
            ${stylesHtml}
            <style>
                body { padding: 20px; font-family: 'Inter', sans-serif; background: #fff; margin: 0; }
                .invoice-wrapper-print { background: white !important; }
                .invoice-container { box-shadow: none !important; margin: 0 !important; width: 100% !important; padding: 0 !important; }
            </style>
        </head>
        <body>
            <div class="invoice-wrapper-print">
                ${printContents}
            </div>
        </body>
        </html>
    `);
    printWindow.document.close();
    printWindow.focus();
    setTimeout(() => {
        printWindow.print();
        printWindow.close();
    }, 250);
};

const goHome = () => router.push('/');
</script>

<template>
    <div class="container py-5 mt-5 invoice-page" style="min-height: 80vh;">
        <div v-if="isLoading" class="text-center mt-5 py-5 text-muted">
            <i class="fas fa-circle-notch fa-spin fa-3x mb-3 text-warning"></i>
            <h4>Đang tính toán hóa đơn...</h4>
        </div>

        <div v-else-if="notFound" class="text-center mt-5 py-5">
            <i class="fas fa-file-invoice fa-4x text-muted mb-3"></i>
            <h3 class="fw-bold">Không tìm thấy hóa đơn #{{ billId }}</h3>
            <p class="text-secondary">Hóa đơn không tồn tại hoặc bạn không có quyền xem.</p>
            <button @click="goHome" class="btn btn-warning mt-3 px-4 py-2">Quay lại trang chủ</button>
        </div>

        <div v-else class="row justify-content-center">
            <div class="col-lg-10">
                <div class="d-flex align-items-center justify-content-between mb-4 invoice-controls">
                    <button @click="goHome" class="btn btn-light shadow-sm">
                        <i class="fas fa-arrow-left me-2"></i> Quay lại
                    </button>
                    <div class="d-flex gap-2">
                        <button class="btn btn-outline-success shadow-sm" @click="printInvoice">
                            <i class="fas fa-print me-2"></i> In hóa đơn
                        </button>
                        <button class="btn btn-success shadow-sm" @click="downloadPDF" :disabled="isPrinting">
                            <i v-if="isPrinting" class="fas fa-spinner fa-spin me-2"></i>
                            <i v-else class="fas fa-download me-2"></i> {{ isPrinting ? 'Đang xuất PDF...' : 'Tải File PDF' }}
                        </button>
                    </div>
                </div>

                <div class="invoice-wrapper-print bg-white p-4 p-md-5 rounded-4 shadow-sm" ref="invoiceRef">
                    <div class="inv-header">
                        <div class="inv-header-left">
                            <div class="inv-logo">
                                <img :src="state.generalImages?.['Logo'] ? Helper.GetImageUrl(state.generalImages['Logo']) : '/images/logotech.png'" alt="Logo" style="height: 40px; margin-bottom: 8px; object-fit: contain; max-width: 150px;">
                            </div>
                            <div class="inv-slogan">Chuyên thiết bị và phụ kiện thể thao chính hãng</div>
                            <div class="inv-contact-info">
                                <div><i class="fas fa-map-marker-alt" style="width: 16px;"></i> Địa chỉ: 67/7 Trương Định, KV Vĩnh Phú, P An Nhơn Bác, Gia Lai</div>
                                <div><i class="fas fa-phone-alt" style="width: 16px;"></i> Hotline: 19008089</div>
                                <div><i class="fas fa-envelope" style="width: 16px;"></i> Email: support@hcshop.com</div>
                                <div><i class="fas fa-globe" style="width: 16px;"></i> Website: www.hcshop.com</div>
                            </div>
                        </div>
                        <div class="inv-header-right">
                            <h2 class="inv-title">HÓA ĐƠN BÁN HÀNG</h2>
                            <div class="inv-subtitle">SALES INVOICE</div>
                            <table class="inv-meta">
                                <tr>
                                    <td class="text-left whitespace-nowrap">Mã đơn hàng:</td>
                                    <td class="text-success font-bold uppercase text-left pl-2">#{{ printBillData?.orderbill?.id || '---' }}</td>
                                </tr>
                                <tr>
                                    <td class="text-left whitespace-nowrap">Ngày đặt:</td>
                                    <td class="text-left pl-2">{{ printBillData?.createDate ? Helper.DateFormat(printBillData?.createDate) : '---' }}</td>
                                </tr>
                                <tr>
                                    <td class="text-left whitespace-nowrap">Trạng thái:</td>
                                    <td class="text-success font-bold text-left pl-2">Đã thanh toán</td>
                                </tr>
                            </table>
                        </div>
                    </div>

                    <div class="inv-divider"></div>

                    <div class="inv-info-section">
                        <div class="inv-info-box">
                            <div class="inv-info-title">THÔNG TIN KHÁCH HÀNG</div>
                            <table class="inv-info-table">
                                <tr><td class="lbl">Khách hàng:</td><td class="val font-bold">{{ printBillData?.orderbill?.customerName }}</td></tr>
                                <tr><td class="lbl">Điện thoại:</td><td class="val">{{ printBillData?.orderbill?.phone }}</td></tr>
                                <tr><td class="lbl">Email:</td><td class="val">{{ printBillData?.orderbill?.email || '---' }}</td></tr>
                                <tr><td class="lbl">Địa chỉ:</td><td class="val">{{ printBillData?.orderbill?.addressO }}</td></tr>
                                <tr><td class="lbl">Tên người nhận:</td><td class="val">{{ printBillData?.orderbill?.receiverName || '---' }}</td></tr>
                                <tr><td class="lbl">SĐT người nhận:</td><td class="val">{{ printBillData?.orderbill?.receiverPhone || '---' }}</td></tr>
                            </table>
                        </div>
                        <div class="inv-info-box">
                            <div class="inv-info-title">THÔNG TIN GIAO NHẬN</div>
                            <table class="inv-info-table">
                                <tr><td class="lbl">Phương thức:</td><td class="val">{{ printBillData?.orderbill?.shipMethod?.nameSM || 'Giao tận nơi' }}</td></tr>
                                <tr><td class="lbl">DV vận chuyển:</td><td class="val">Standard Delivery</td></tr>
                                <tr><td class="lbl">Thanh toán:</td><td class="val">{{ printBillData?.orderbill?.methodofPayment?.name_mop || 'VNPAY' }}</td></tr>
                                <tr><td class="lbl">Ghi chú:</td><td class="val italic">Không có ghi chú.</td></tr>
                            </table>
                        </div>
                    </div>

                    <table class="inv-items-table">
                        <thead>
                            <tr>
                                <th style="width: 50px; text-align: center;">STT</th>
                                <th>TÊN SẢN PHẨM / THUỘC TÍNH</th>
                                <th style="width: 50px; text-align: center;">SL</th>
                                <th style="text-align: right;">ĐƠN GIÁ</th>
                                <th style="text-align: right;">THÀNH TIỀN</th>
                                <th style="text-align: center;">BẢO HÀNH</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr v-for="(it, idx) in printOrderItems" :key="idx">
                                <td style="text-align: center;">{{ idx + 1 }}</td>
                                <td>
                                    <div class="inv-prod-name">{{ it.product?.name }}</div>
                                    <div class="inv-prod-attrs">
                                        <span v-if="it.color" class="inv-attr">Màu: {{ it.color.nameColor }}</span>
                                        <span v-if="it.dimensions" class="inv-attr">Kích cỡ: {{ it.dimensions.nameD }}</span>
                                        <span v-if="it.material" class="inv-attr">Chất liệu: {{ it.material.nameMaterial }}</span>
                                    </div>
                                </td>
                                <td style="text-align: center;">{{ it.amount }}</td>
                                <td style="text-align: right;">{{ Helper.ToMoney(it.price) }}</td>
                                <td style="text-align: right;">{{ Helper.ToMoney(it.amount * it.price) }}</td>
                                <td style="text-align: center; font-size: 11px;">Không bảo hành</td>
                            </tr>
                            <tr v-if="printOrderItems.length === 0">
                                <td colspan="6" class="text-center text-secondary py-4">Không có sản phẩm</td>
                            </tr>
                        </tbody>
                    </table>

                    <div class="inv-summary-section">
                        <div class="inv-policy">
                            <div class="inv-policy-title">Cam kết & Chính sách đổi trả:</div>
                            <ul>
                                <li>Được kiểm tra hàng trước khi nhận và thanh toán.</li>
                                <li>Hỗ trợ đổi trả sản phẩm trong vòng 7 ngày nếu lỗi sản xuất.</li>
                                <li>Giữ lại hóa đơn để được bảo hành sản phẩm chính hãng.</li>
                            </ul>
                        </div>
                        <div class="inv-totals">
                            <table class="inv-totals-table">
                                <tr>
                                    <td>Tạm tính:</td>
                                    <td class="font-bold">{{ Helper.ToMoney(printBillData?.totalMoney) }}</td>
                                </tr>
                                <tr>
                                    <td>Giảm giá voucher:</td>
                                    <td class="font-bold">-{{ Helper.ToMoney(printBillData?.discount || 0) }}</td>
                                </tr>
                                <tr class="inv-total-row">
                                    <td class="uppercase font-bold">TỔNG THANH TOÁN:</td>
                                    <td class="text-success font-bold" style="font-size: 1.25rem;">{{ Helper.ToMoney(printBillData?.totalMoneyaftersaleoff) }}</td>
                                </tr>
                            </table>
                        </div>
                    </div>

                    <div class="inv-signatures" style="display: flex; justify-content: space-between; margin-top: 40px;">
                        <div class="inv-sig-box" style="text-align: center; margin-left: 30px;">
                            <div class="font-bold" style="color: #1e293b;">Người mua hàng</div>
                            <div class="italic text-secondary" style="font-size: 11px; margin-bottom: 60px;">(Ký, ghi rõ họ tên)</div>
                            <div class="inv-sig-name fw-bold">{{ printBillData?.orderbill?.customerName }}</div>
                        </div>
                        <div class="inv-sig-box" style="text-align: center; margin-right: 30px;">
                            <div class="font-bold" style="color: #1e293b;">Người lập hóa đơn</div>
                            <div class="italic text-secondary" style="font-size: 11px; margin-bottom: 60px;">(Ký, đóng dấu đại diện)</div>
                            <div class="inv-sig-name fw-bold">Bộ phận bán hàng</div>
                        </div>
                    </div>

                    <div class="inv-footer-print text-center mt-5 pt-3" style="border-top: 1px solid #e2e8f0; font-size: 12px; color: #64748b;">
                        <div class="fw-bold mb-1">CẢM ƠN QUÝ KHÁCH ĐÃ MUA SẮM TẠI HCSHOP!</div>
                        <div>Hẹn gặp lại quý khách lần mua sắm tiếp theo.</div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</template>

<style scoped>
.invoice-page {
    font-family: 'Inter', system-ui, -apple-system, sans-serif;
    color: #334155;
}
.invoice-wrapper-print {
    border: 1px solid #e2e8f0;
}
.inv-header {
    display: flex;
    justify-content: space-between;
    margin-bottom: 24px;
}
.inv-header-left {
    flex: 1;
}
.inv-slogan {
    font-size: 11px;
    color: #64748b;
    margin-bottom: 12px;
    font-style: italic;
}
.inv-contact-info {
    font-size: 11px;
    color: #475569;
    line-height: 1.6;
}
.inv-header-right {
    text-align: right;
}
.inv-title {
    font-size: 22px;
    font-weight: 800;
    color: #1e40af;
    margin: 0;
    letter-spacing: 0.5px;
}
.inv-subtitle {
    font-size: 12px;
    color: #64748b;
    letter-spacing: 2px;
    margin-bottom: 16px;
}
.inv-meta {
    margin-left: auto;
    font-size: 12px;
}
.inv-meta td {
    padding: 3px 0;
}
.inv-divider {
    height: 4px;
    background: linear-gradient(90deg, #1e40af 0%, #3b82f6 100%);
    margin: 0 0 24px 0;
    border-radius: 2px;
}
.inv-info-section {
    display: flex;
    gap: 30px;
    margin-bottom: 24px;
}
.inv-info-box {
    flex: 1;
    background: #f8fafc;
    border-radius: 8px;
    border: 1px solid #f1f5f9;
    padding: 16px;
}
.inv-info-title {
    font-size: 12px;
    font-weight: 700;
    color: #1e293b;
    margin-bottom: 12px;
    border-bottom: 1px solid #e2e8f0;
    padding-bottom: 8px;
    letter-spacing: 0.5px;
}
.inv-info-table {
    width: 100%;
    font-size: 12px;
}
.inv-info-table tr td {
    padding: 4px 0;
    vertical-align: top;
}
.inv-info-table .lbl {
    color: #64748b;
    width: 110px;
}
.inv-info-table .val {
    color: #1e293b;
}
.inv-items-table {
    width: 100%;
    border-collapse: collapse;
    margin-bottom: 24px;
    font-size: 12px;
}
.inv-items-table th {
    background: #f1f5f9;
    color: #475569;
    font-weight: 600;
    padding: 10px;
    border-bottom: 2px solid #e2e8f0;
}
.inv-items-table td {
    padding: 12px 10px;
    border-bottom: 1px dashed #e2e8f0;
    vertical-align: middle;
}
.inv-prod-name {
    font-weight: 600;
    color: #1e293b;
    margin-bottom: 4px;
}
.inv-attr {
    font-size: 11px;
    color: #64748b;
    background: #f8fafc;
    padding: 2px 6px;
    border-radius: 4px;
    margin-right: 6px;
    display: inline-block;
    border: 1px solid #e2e8f0;
}
.inv-summary-section {
    display: flex;
    justify-content: space-between;
    gap: 30px;
}
.inv-policy {
    flex: 1;
    font-size: 11px;
    color: #64748b;
    background: #f8fafc;
    padding: 16px;
    border-radius: 8px;
    border: 1px dashed #cbd5e1;
}
.inv-policy-title {
    font-weight: 600;
    color: #334155;
    margin-bottom: 8px;
}
.inv-policy ul {
    margin: 0;
    padding-left: 20px;
}
.inv-policy li {
    margin-bottom: 4px;
}
.inv-totals {
    width: 300px;
}
.inv-totals-table {
    width: 100%;
    font-size: 13px;
}
.inv-totals-table td {
    padding: 6px 0;
    text-align: right;
}
.inv-totals-table td:first-child {
    color: #64748b;
}
.inv-totals-table td:last-child {
    color: #1e293b;
}
.inv-total-row td {
    padding-top: 12px;
    border-top: 2px solid #e2e8f0;
}
.whitespace-nowrap {
    white-space: nowrap;
}
</style>
