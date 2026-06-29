<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue';
import axios from 'axios';
import Helper from '../../helper/helper';
import Toast from 'primevue/toast';
import { useToast } from 'primevue/usetoast';

const toast = useToast();
const API = 'http://localhost:8081/order/admin/delete-history';

const list = ref<any[]>([]);
const totalItems = ref(0);
const totalPages = ref(0);
const loading = ref(false);

const search = ref('');
const pageSize = ref(10);
const currentPage = ref(0);
const sortOption = ref('deletedDate,desc');
const pageSizeOptions = [10, 20, 50, 100];

const loadData = async () => {
    loading.value = true;
    try {
        const params: Record<string, string | number> = {
            page: currentPage.value,
            size: pageSize.value,
            sort: sortOption.value
        };
        if (search.value.trim()) params.search = search.value.trim();
        
        const res = await axios.get(API, { params });
        list.value = res.data.content || [];
        totalItems.value = res.data.totalElements || 0;
        totalPages.value = res.data.totalPages || 0;
    } catch {
        toast.add({ severity: 'error', summary: 'Lỗi', detail: 'Không thể tải lịch sử xóa', life: 2000 });
    } finally {
        loading.value = false;
    }
};

const deleteHistory = async (id: number) => {
    if (!confirm('Bạn có muốn xóa bản ghi lịch sử này không?')) return;
    try {
        await axios.delete(`${API}/${id}`);
        toast.add({ severity: 'success', summary: 'Thành công', detail: 'Đã xóa bản ghi lịch sử', life: 1500 });
        loadData();
    } catch {
        toast.add({ severity: 'error', summary: 'Lỗi', detail: 'Xóa thất bại', life: 2000 });
    }
};

const exportExcel = () => {
    window.open(`${API}/export-excel`, '_blank');
};

const pages = computed(() => {
    const arr: number[] = [];
    const max = 5;
    let start = Math.max(0, currentPage.value - 2);
    let end = Math.min(totalPages.value, start + max);
    if (end - start < max) start = Math.max(0, end - max);
    for (let i = start; i < end; i++) arr.push(i);
    return arr;
});

const goToPage = (p: number) => {
    if (p >= 0 && p < totalPages.value) currentPage.value = p;
};

let timeout: ReturnType<typeof setTimeout> | null = null;
watch(search, () => {
    if (timeout) clearTimeout(timeout);
    timeout = setTimeout(() => { currentPage.value = 0; loadData(); }, 400);
});
watch([pageSize, sortOption], () => { currentPage.value = 0; loadData(); });
watch(currentPage, () => loadData());

onMounted(() => {
    loadData();
});
</script>

<template>
    <div class="vc-page">
        <Toast />

        <div class="vc-header">
            <div class="vc-header-left">
                <i class="fas fa-history vc-icon"></i>
                <h2>Lịch sử xóa đơn hàng</h2>
            </div>
            <div class="vc-header-actions">
                <button class="vc-btn-export" @click="exportExcel">
                    <i class="fas fa-file-excel me-2"></i>Xuất Excel
                </button>
            </div>
        </div>

        <div class="vc-toolbar">
            <div class="vc-toolbar-left">
                <div class="vc-select-group">
                    <label>Hiển thị:</label>
                    <select v-model="pageSize">
                        <option v-for="o in pageSizeOptions" :key="o" :value="o">{{ o }}</option>
                    </select>
                </div>
                <div class="vc-select-group">
                    <label>Sắp xếp:</label>
                    <select v-model="sortOption">
                        <option value="deletedDate,desc">Ngày xóa (Mới nhất)</option>
                        <option value="deletedDate,asc">Ngày xóa (Cũ nhất)</option>
                    </select>
                </div>
            </div>
            <div class="vc-toolbar-right">
                <div class="vc-search-box">
                    <i class="fas fa-search"></i>
                    <input type="text" v-model="search" placeholder="Mã đơn, khách hàng, SĐT, sản phẩm...">
                </div>
            </div>
        </div>

        <div class="vc-table-wrapper">
            <table class="vc-table">
                <thead>
                    <tr>
                        <th style="width:50px">STT</th>
                        <th style="width:120px">ID đơn hàng</th>
                        <th>Tên sản phẩm</th>
                        <th style="width:50px">SL</th>
                        <th style="width:100px">Giá trị</th>
                        <th style="width:100px">Giảm giá</th>
                        <th style="width:80px">Kích cỡ</th>
                        <th style="width:80px">Màu sắc</th>
                        <th>Khách hàng</th>
                        <th>Số điện thoại</th>
                        <th style="width:120px">Trạng thái</th>
                        <th style="width:120px">Ngày tạo</th>
                        <th style="width:120px">Ngày sửa</th>
                        <th style="width:120px">Ngày xóa</th>
                        <th style="width:70px">Thao tác</th>
                    </tr>
                </thead>
                <tbody>
                    <tr v-if="loading">
                        <td colspan="15" class="text-center py-5"><i class="fas fa-spinner fa-spin"></i> Đang tải...</td>
                    </tr>
                    <tr v-else-if="list.length === 0">
                        <td colspan="15" class="text-center py-5">Không tìm thấy lịch sử xóa nào</td>
                    </tr>
                    <tr v-for="(item, idx) in list" :key="item.id" class="vc-row">
                        <td class="text-center">{{ currentPage * pageSize + idx + 1 }}</td>
                        <td class="text-center"><small class="text-xs">{{ item.orderId }}</small></td>
                        <td class="truncate-2" :title="item.productName">{{ item.productName }}</td>
                        <td class="text-center">{{ item.amount }}</td>
                        <td class="text-right">{{ Helper.ToMoney(item.price) }}</td>
                        <td class="text-right text-green-600">{{ Helper.ToMoney(item.discount || 0) }}</td>
                        <td class="text-center">{{ item.dimensions || '—' }}</td>
                        <td class="text-center">{{ item.color || '—' }}</td>
                        <td>{{ item.customerName }}</td>
                        <td>{{ item.phone }}</td>
                        <td class="text-center">
                            <span class="vc-status-badge">{{ item.statusName }}</span>
                        </td>
                        <td class="text-center"><small>{{ item.orderCreatedDate ? Helper.DateFormat(item.orderCreatedDate) : '—' }}</small></td>
                        <td class="text-center"><small>{{ item.orderUpdatedDate ? Helper.DateFormat(item.orderUpdatedDate) : '—' }}</small></td>
                        <td class="text-center"><small class="fw-bold text-danger">{{ item.deletedDate ? Helper.DateFormat(item.deletedDate) : '—' }}</small></td>
                        <td class="text-center">
                            <button class="vc-action-btn vc-delete" @click="deleteHistory(item.id)">
                                <i class="fas fa-trash"></i>
                            </button>
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>

        <div class="vc-pagination-bar" v-if="totalPages > 0">
            <div>
                Hiển thị {{ currentPage * pageSize + 1 }} - {{ Math.min((currentPage + 1) * pageSize, totalItems) }} / {{ totalItems }} mục
            </div>
            <div class="vc-pagination">
                <button class="vc-page-btn" :disabled="currentPage === 0" @click="goToPage(currentPage - 1)">
                    <i class="fas fa-chevron-left"></i>
                </button>
                <button v-for="p in pages" :key="p" class="vc-page-btn" :class="{ 'vc-page-active': p === currentPage }" @click="goToPage(p)">
                    {{ p + 1 }}
                </button>
                <button class="vc-page-btn" :disabled="currentPage >= totalPages - 1" @click="goToPage(currentPage + 1)">
                    <i class="fas fa-chevron-right"></i>
                </button>
            </div>
        </div>
    </div>
</template>

<style scoped>
.vc-page { padding: 24px; font-family: 'Inter', sans-serif; }
.vc-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 24px; border-bottom: 2px solid #f1f5f9; padding-bottom: 16px; }
.vc-header-left { display: flex; align-items: center; gap: 12px; }
.vc-icon { font-size: 28px; color: #ef4444; }
.vc-header-left h2 { margin: 0; font-size: 22px; font-weight: 700; color: #1e293b; }

.vc-toolbar { display: flex; justify-content: space-between; align-items: center; background: #f8fafc; padding: 12px 16px; border-radius: 12px; margin-bottom: 16px; border: 1px solid #e2e8f0; }
.vc-toolbar-left { display: flex; gap: 20px; }
.vc-select-group { display: flex; align-items: center; gap: 8px; font-size: 14px; }
.vc-select-group select { padding: 6px 12px; border-radius: 6px; border: 1px solid #cbd5e1; outline: none; }
.vc-search-box { display: flex; align-items: center; gap: 8px; background: white; border: 1px solid #cbd5e1; padding: 8px 16px; border-radius: 8px; width: 350px; }
.vc-search-box input { border: none; outline: none; font-size: 14px; width: 100%; }

.vc-table-wrapper { border-radius: 12px; overflow-x: auto; border: 1px solid #e2e8f0; box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.1); }
.vc-table { width: 100%; min-width: 1500px; border-collapse: collapse; background: white; }
.vc-table thead { background: #f1f5f9; }
.vc-table th { padding: 14px 16px; text-align: left; font-size: 12px; font-weight: 600; color: #475569; text-transform: uppercase; white-space: nowrap; border-bottom: 2px solid #e2e8f0; }
.vc-table td { padding: 12px 16px; border-top: 1px solid #f1f5f9; color: #1e293b; font-size: 13px; }
.vc-row:hover { background: #f8fafc; }

.truncate-2 { display: -webkit-box; -webkit-line-clamp: 2; line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; white-space: normal; }
.vc-status-badge { background: #f1f5f9; color: #475569; padding: 4px 10px; border-radius: 20px; font-size: 11px; font-weight: 700; border: 1px solid #e2e8f0; }
.vc-action-btn { width: 32px; height: 32px; border: none; border-radius: 6px; cursor: pointer; display: flex; align-items: center; justify-content: center; }
.vc-delete { background: #fee2e2; color: #991b1b; }
.vc-delete:hover { background: #fecaca; }

.vc-pagination-bar { display: flex; justify-content: space-between; align-items: center; margin-top: 20px; font-size: 14px; color: #64748b; }
.vc-pagination { display: flex; gap: 6px; }
.vc-page-btn { padding: 8px 14px; border: 1px solid #e2e8f0; border-radius: 8px; background: white; cursor: pointer; }
.vc-page-active { background: #ef4444; color: white; border-color: #ef4444; }

.vc-btn-export { background: #16a34a; color: white; border: none; padding: 10px 20px; border-radius: 8px; font-weight: 600; cursor: pointer; display: flex; align-items: center; }
.text-right { text-align: right; }
.text-center { text-align: center; }
.text-green-600 { color: #16a34a; }
.text-danger { color: #ef4444; }
.fw-bold { font-weight: 700; }
.text-xs { font-size: 0.75rem; }
</style>
