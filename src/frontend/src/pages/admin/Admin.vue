<script setup lang="ts">
import {MyApp, state} from '../../app/MyApp';
import {onMounted, ref} from 'vue';
import BackToTop from '../../components/BackToTop.vue';
import Helper from '../../helper/helper';
import AdminChatWidget from '../../components/AdminChatWidget.vue';
import axios from 'axios';
import { useRouter } from 'vue-router';

const router = useRouter();
const newOrderNotifications = ref<any[]>([]);
const isDropdownOpen = ref(false);
const isChatDropdownOpen = ref(false);

const toggleDropdown = () => {
    isChatDropdownOpen.value = false; // Đóng chat nếu đang mở
    isDropdownOpen.value = !isDropdownOpen.value;
};

const toggleChatDropdown = () => {
    isDropdownOpen.value = false; // Đóng đơn hàng nếu đang mở
    isChatDropdownOpen.value = !isChatDropdownOpen.value;
};

const closeDropdown = () => {
    isDropdownOpen.value = false;
    isChatDropdownOpen.value = false;
};

const fetchNewOrders = async () => {
    if (!state.isAuthenticated) return;
    try {
        const res = await axios.get('http://localhost:8081/order/admin/all?page=0&size=10&sort=newest');
        const latestOrders = res.data.content || [];
        
        const news = latestOrders.filter((o: any) => 
            !state.seenOrderIds.includes(o.id) && 
            !newOrderNotifications.value.some(existing => existing.id === o.id)
        );

        if (news.length > 0) {
            newOrderNotifications.value = [...news, ...newOrderNotifications.value].slice(0, 20);
        }
    } catch (err) {
        console.error("Error fetching new orders:", err);
    }
};

const goToOrder = (order: any) => {
    MyApp.getInstance().markOrderAsSeen(order.id);
    // Không xóa khỏi newOrderNotifications.value ở đây nữa để nó ở lại danh sách
    closeDropdown();
    router.push(`/admin/bill/all?search=${order.id}&highlight=${order.id}`);
};

const removeNotify = (id: any) => {
    MyApp.getInstance().markOrderAsSeen(id);
    newOrderNotifications.value = newOrderNotifications.value.filter(o => o.id !== id);
};

const clearAll = () => {
    newOrderNotifications.value.forEach(o => MyApp.getInstance().markOrderAsSeen(o.id));
    newOrderNotifications.value = [];
};
const clearAllChat = () => {
    state.chatNotifications = [];
};

const openChat = (notif: any) => {
    state.selectedChatUserId = notif.userId;
    // Đánh dấu đã đọc thay vì xóa khỏi n.userId để nó ở lại danh sách
    const n = state.chatNotifications.find(x => x.userId.toString() === notif.userId.toString());
    if (n) n.isRead = true;
    closeDropdown();
};

const removeChatNotify = (userId: any) => {
    state.chatNotifications = state.chatNotifications.filter(n => n.userId.toString() !== userId.toString());
};


// Đã xóa watch lọc seenOrderIds để thông báo ở lại danh sách

onMounted(async () => {
  await MyApp.getInstance().authenticate();
  if (state.isAuthenticated) {
    fetchNewOrders();
    setInterval(fetchNewOrders, 10000); // Polling every 10s for "real-time" feel
  }
  window.addEventListener('click', (e: MouseEvent) => {
      const target = e.target as HTMLElement;
      if (!target.closest('.nav-item.dropdown')) {
          closeDropdown();
      }
  });
})
</script>
<template>
  <nav class="main-header navbar navbar-expand navbar-white navbar-light">

    <ul class="navbar-nav">
      <li class="nav-item">
        <a class="nav-link" data-widget="pushmenu" href="#" role="button"><i class="fas fa-bars"></i></a>
      </li>
      <li class="nav-item d-none d-sm-inline-block">
        <a href="/" class="nav-link">Shop</a>
      </li>
      <li class="nav-item d-none d-sm-inline-block">
        <a href="#" class="nav-link">Contact</a>
      </li>
    </ul>
    <ul class="navbar-nav ml-auto">
      <li class="nav-item dropdown">
        <a class="nav-link" href="#" role="button" @click.prevent="toggleChatDropdown">
          <i class="fas fa-comments"></i>
          <span v-if="state.chatNotifications.filter(n => !n.isRead).length > 0" class="badge badge-info navbar-badge">
            {{ state.chatNotifications.filter(n => !n.isRead).length }}
          </span>
        </a>
        <div :class="{ 'show': isChatDropdownOpen }" class="dropdown-menu dropdown-menu-lg dropdown-menu-right notification-dropdown" style="left: inherit; right: 0px;">
          <div class="dropdown-header d-flex justify-content-between align-items-center py-2">
            <span class="font-weight-bold text-dark">Tin nhắn mới ({{ state.chatNotifications.length }})</span>
            <a href="#" class="text-warning text-sm" @click.prevent="clearAllChat">Xóa tất cả</a>
          </div>
          <div class="dropdown-divider"></div>
          <div v-if="state.chatNotifications.length === 0" class="dropdown-item text-center py-4 text-muted">
             Không có tin nhắn mới
          </div>
          <div v-else class="notification-list">
            <a v-for="notif in state.chatNotifications" :key="notif.userId" href="#" class="dropdown-item notification-item" @click.prevent="openChat(notif)">
              <div class="media align-items-center">
                <div class="notification-icon-chat">
                  <img :src="notif.avatar || 'https://www.w3schools.com/howto/img_avatar.png'" class="avatar-chat shadow-sm" />
                  <span v-if="notif.count > 1" class="chat-badge-inner">{{ notif.count }}</span>
                </div>
                <div class="media-body">
                  <h3 class="dropdown-item-title font-weight-bold text-sm">
                    {{ notif.name }}
                    <span class="float-right text-muted" @click.stop="removeChatNotify(notif.userId)"><i class="fas fa-times"></i></span>
                  </h3>
                  <p class="text-xs text-muted mb-0 text-truncate" style="max-width: 180px;">{{ notif.lastMessage }}</p>
                  <p class="text-xs text-info mt-1">{{ Helper.DateFormat(notif.timestamp) }}</p>
                </div>
              </div>
            </a>
          </div>
        </div>
      </li>

      <li class="nav-item dropdown">
        <a class="nav-link" href="#" role="button" @click.prevent="toggleDropdown">
          <i class="fas fa-shopping-bag"></i>
          <span v-if="newOrderNotifications.filter(o => !state.seenOrderIds.includes(o.id)).length > 0" class="badge badge-warning navbar-badge">
            {{ newOrderNotifications.filter(o => !state.seenOrderIds.includes(o.id)).length }}
          </span>
        </a>
        <div :class="{ 'show': isDropdownOpen }" class="dropdown-menu dropdown-menu-lg dropdown-menu-right notification-dropdown" style="left: inherit; right: 0px;">
          <div class="dropdown-header d-flex justify-content-between align-items-center py-2">
            <span class="font-weight-bold text-dark">Đơn hàng mới ({{ newOrderNotifications.length }})</span>
            <a href="#" class="text-warning text-sm" @click.prevent="clearAll">Xóa tất cả</a>
          </div>
          <div class="dropdown-divider"></div>
          <div v-if="newOrderNotifications.length === 0" class="dropdown-item text-center py-4 text-muted">
             Không có đơn hàng mới
          </div>
          <div v-else class="notification-list">
            <a v-for="order in newOrderNotifications" :key="order.id" href="#" class="dropdown-item notification-item" @click.prevent="goToOrder(order)">
              <div class="media align-items-center">
                <div class="notification-icon bg-warning-light">
                  <i class="fas fa-box text-warning"></i>
                </div>
                <div class="media-body">
                  <h3 class="dropdown-item-title font-weight-bold text-sm">
                    Đơn hàng mới
                    <span class="float-right text-muted" @click.stop="removeNotify(order.id)"><i class="fas fa-times"></i></span>
                  </h3>
                  <p class="text-xs text-muted mb-0">ID: #{{ order.id }}</p>
                  <p class="text-xs text-muted">Khách: {{ order.customerName }}</p>
                </div>
              </div>
            </a>
          </div>
        </div>
      </li>
    </ul>
  </nav>
  <aside style="position:fixed; display:flex; flex-direction:column; height:100vh; overflow:hidden;" class="main-sidebar sidebar-dark-primary elevation-4">

    <a href="index3.html" class="brand-link text-center">
      <img :src="state.generalImages?.['Logo'] ? Helper.GetImageUrl(state.generalImages['Logo']) : '/images/logotech.png'" alt="AdminLTE Logo" class="brand-image img-circle elevation-3"
           style="border-radius:100px">
      <span class="brand-text font-weight-light">HC TECH</span>
    </a>

    <div class="sidebar" style="flex:1; overflow-y:auto; overflow-x:hidden;">

      <div class="user-panel mt-3 pb-3 mb-3 d-flex">
        <div class="image">
          <img :src="state.generalImages?.['Logo'] ? Helper.GetImageUrl(state.generalImages['Logo']) : '/images/logotech.png'" class="img-circle elevation-2" alt="User Image">
        </div>
        <div class="info">
          <a href="#" class="d-block text-uppercase fw-bold">{{ state.user?.nameUser || state.user?.email.split('@')[0] }}</a>
        </div>
      </div>

      <div class="form-inline">
        <div class="input-group" data-widget="sidebar-search">
          <input class="form-control form-control-sidebar" type="search" placeholder="Search"
                 aria-label="Search">
          <div class="input-group-append">
            <button class="btn btn-sidebar">
              <i class="fas fa-search fa-fw"></i>
            </button>
          </div>
        </div>
      </div>

      <nav class="mt-2">
        <ul class="nav nav-pills nav-sidebar flex-column" data-widget="treeview" role="menu"
            data-accordion="false">
          <li class="nav-item">
            <router-link to="/admin/dashboard" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-th"></i>
              <p>
                Dashboard
                <span class="right badge badge-danger">New</span>
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/user" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-users"></i>
              <p>
                Users
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/product" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-shopping-bag"></i>
              <p>
                Products
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/inventory" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-warehouse"></i>
              <p>
                Quản lý tồn kho
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/category" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-list"></i>
              <p>
                Category
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/color" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-paint-brush"></i>
              <p>
                Colors
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/material" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-box-open"></i>
              <p>
                Materials
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/product-color" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-palette"></i>
              <p>
                Product Color
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/product-material" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-industry"></i>
              <p>
                Product Material
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/product-dimensions" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-ruler-combined"></i>
              <p>
                Product Dimensions
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/saleoff" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-tag"></i>
              <p>
                Khuyến mãi
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/supplier" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-truck"></i>
              <p>
                Nhà cung cấp
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/reviews" active-class="active" class="nav-link" :class="{ 'bg-success': $route.path === '/admin/reviews' }">
              <i class="nav-icon fas fa-thumbs-up"></i>
              <p>
                Đánh giá sản phẩm
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/wishlists" active-class="active" class="nav-link" :class="{ 'bg-success': $route.path === '/admin/wishlists' }">
              <i class="nav-icon fas fa-heart"></i>
              <p>
                Ưa thích
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/post" active-class="active" class="nav-link" :class="{ 'bg-success': $route.path === '/admin/post' }">
              <i class="nav-icon fas fa-newspaper"></i>
              <p>
                Bài viết
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/general-images" active-class="active" class="nav-link" :class="{ 'bg-success': $route.path === '/admin/general-images' }">
              <i class="nav-icon fas fa-image"></i>
              <p>
                Ảnh chung
              </p>
            </router-link>
          </li>
          <li class="nav-item">
            <router-link to="/admin/bills" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-file-invoice-dollar"></i>
              <p>
                Quản lý Hóa đơn
              </p>
            </router-link>
          </li>
          
          <li class="nav-item">
            <router-link to="/admin/bill/1" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-file-invoice"></i>
              <p>
                Đơn hàng
              </p>
            </router-link>
          </li>

          <li class="nav-item">
            <router-link to="/admin/order-delete-history" active-class="active" class="nav-link" :class="{ 'bg-success': $route.path === '/admin/order-delete-history' }">
              <i class="nav-icon fas fa-history"></i>
              <p>
                Lịch sử xóa đơn hàng
              </p>
            </router-link>
          </li>
          
          <li class="nav-item">
            <router-link to="/admin/contact" active-class="active" class="nav-link">
              <i class="nav-icon fas fa-envelope"></i>
              <p>Tin nhắn liên hệ</p>
            </router-link>
          </li>

          <li class="nav-item">
            <router-link to="/admin/customer-care" active-class="active" class="nav-link" :class="{ 'bg-success': $route.path === '/admin/customer-care' }">
              <i class="nav-icon fas fa-headset"></i>
              <p>Chăm sóc khách hàng</p>
            </router-link>
          </li>
          
          <li class="nav-item">
            <a href="#" class="nav-link" @click="() => { MyApp.getInstance().clearState(); $router.push('/admin-login'); }">
              <i class="nav-icon fas fa-sign-out-alt"></i>
              <p>Đăng xuất</p>
            </a>
          </li>
        </ul>
      </nav>

    </div>

  </aside>

  <div class="content-wrapper">
    <router-view></router-view>
  </div>


  <footer class="main-footer">

    <strong>Copyright &copy; 2026 <a href="https://www.linkedin.com/in/cuongnguyenhong96/" target="_blank">Nguyễn Hồng Cường</a></strong>.
  </footer>

  <BackToTop />
  <AdminChatWidget v-if="state.isAuthenticated" :initialUserId="state.selectedChatUserId" />
</template>

<style scoped>
.notification-dropdown {
  width: 320px !important;
  padding: 0;
  border-radius: 12px;
  overflow: hidden;
  box-shadow: 0 10px 15px -3px rgba(0, 0, 0, 0.1);
  border: 1px solid #f1f5f9;
}
.notification-list {
  max-height: 350px;
  overflow-y: auto;
}
.notification-item {
  padding: 12px 16px !important;
  transition: 0.2s;
  border-bottom: 1px solid #f8fafc;
}
.notification-item:hover {
  background: #fffbeb !important;
}
.notification-icon {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 12px;
}
.bg-warning-light {
  background: #fef9c3;
}
.notification-icon-chat {
  position: relative;
  margin-right: 12px;
}
.avatar-chat {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  object-fit: cover;
  border: 2px solid #f8fafc;
}
.chat-badge-inner {
  position: absolute;
  top: -2px;
  right: -2px;
  background: #3b82f6;
  color: white;
  font-size: 10px;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: bold;
  border: 2px solid white;
}
/* Custom scrollbar for sidebar */
.sidebar::-webkit-scrollbar {
  width: 4px;
}
.sidebar::-webkit-scrollbar-track {
  background: transparent;
}
.sidebar::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.15);
  border-radius: 4px;
}
.sidebar::-webkit-scrollbar-thumb:hover {
  background: rgba(255, 255, 255, 0.35);
}
/* Firefox */
.sidebar {
  scrollbar-width: thin;
  scrollbar-color: rgba(255,255,255,0.15) transparent;
}
</style>