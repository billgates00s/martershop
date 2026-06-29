<script setup lang="ts">
import { state } from '../app/MyApp';
import Helper from '../helper/helper';

const getImages = (name: string) => {
  const urls = state.generalImages?.[name];
  if (!urls) return [];
  return urls.split(',').map(u => u.trim()).filter(Boolean);
};
</script>

<template>
  <footer class="footer mt-auto py-5 text-white">
    <div class="container">
      <!-- Section 1: Header with Logo -->
      <div class="footer-header mb-5 pb-3 border-bottom border-secondary border-opacity-25">
        <div class="d-flex align-items-center">
          <img 
            :src="state.generalImages?.['Logo'] ? Helper.GetImageUrl(state.generalImages['Logo']) : '/images/logotech.png'" 
            alt="HC SHOP LOGO" 
            class="footer-logo me-3"
          >
          <span class="fs-4 fw-bold text-yellow logo-text">HCSHOP.COM</span>
        </div>
      </div>

      <!-- Section 2: Nav Links -->
      <div class="row g-4 mb-5 card-nav">
        <div class="col-lg-3 col-md-6">
          <h5 class="section-title">CHÍNH SÁCH MUA HÀNG</h5>
          <div class="title-underline mb-3"></div>
          <ul class="list-unstyled">
            <li><router-link to="/about">Chính Sách Bảo Mật</router-link></li>
            <li><router-link to="/about">Chính Sách Giao Hàng</router-link></li>
            <li><router-link to="/about">Chính Sách Thanh Toán</router-link></li>
            <li><router-link to="/about">Chính Sách Bán Hàng</router-link></li>
          </ul>
        </div>
        <div class="col-lg-3 col-md-6">
          <h5 class="section-title">THÔNG TIN HC SHOP</h5>
          <div class="title-underline mb-3"></div>
          <ul class="list-unstyled">
            <li><router-link to="/about">Về chúng tôi</router-link></li>
            <li><router-link to="/guides">Thông tin cần biết</router-link></li>
            <li><router-link to="/guides">Câu hỏi thường gặp</router-link></li>
          </ul>
        </div>
        <div class="col-lg-3 col-md-6">
          <h5 class="section-title">CỘNG ĐỒNG HC SHOP</h5>
          <div class="title-underline mb-3"></div>
          <div class="row g-2 social-links">
            <div class="col-6"><a href="#"><i class="fab fa-facebook me-2"></i> Facebook</a></div>
            <div class="col-6"><a href="#"><i class="fab fa-youtube me-2"></i> Youtube</a></div>
            <div class="col-6"><a href="#"><i class="fab fa-tiktok me-2"></i> Tiktok</a></div>
            <div class="col-6"><a href="#"><i class="fab fa-instagram me-2"></i> Instagram</a></div>
            <div class="col-6"><a href="#"><i class="fab fa-whatsapp me-2"></i> Zalo</a></div>
            <div class="col-6"><a href="#"><i class="fab fa-pinterest me-2"></i> Pinterest</a></div>
          </div>
        </div>
        <div class="col-lg-3 col-md-6">
          <h5 class="section-title">THÔNG TIN LIÊN HỆ</h5>
          <div class="title-underline mb-3"></div>
          <ul class="list-unstyled contact-info">
            <li>Liên hệ HCShop</li>
            <li class="text-yellow fw-bold">Hotline CSKH: 077.685.6666</li>
            <li class="text-yellow">Email: cskh@hcshop.com</li>
          </ul>
        </div>
      </div>

      <!-- Section 3: Partners/Lists -->
      <div class="row g-4 mb-5 pt-4 border-top border-secondary">
        <div class="col-lg-3 col-md-6">
          <h6 class="section-title text-yellow mb-3">DANH SÁCH NGÂN HÀNG</h6>
          <div class="partner-box">
             <img 
               v-for="(img, idx) in getImages('Bank')" 
               :key="idx" 
               :src="Helper.GetImageUrl(img)" 
               alt="Bank Logo"
             >
          </div>
        </div>
        <div class="col-lg-3 col-md-6">
          <h6 class="section-title text-yellow mb-3">PHƯƠNG THỨC THANH TOÁN</h6>
          <div class="partner-box">
             <img 
               v-for="(img, idx) in getImages('Payment')" 
               :key="idx" 
               :src="Helper.GetImageUrl(img)" 
               alt="Payment Logo"
             >
          </div>
        </div>
        <div class="col-lg-3 col-md-6">
          <h6 class="section-title text-yellow mb-3">TRẢ GÓP</h6>
          <div class="partner-box">
             <img 
               v-for="(img, idx) in getImages('Installment')" 
               :key="idx" 
               :src="Helper.GetImageUrl(img)" 
               alt="Installment Logo"
             >
          </div>
        </div>
        <div class="col-lg-3 col-md-6">
          <h6 class="section-title text-yellow mb-3">ĐƠN VỊ VẬN CHUYỂN</h6>
          <div class="partner-box">
             <img 
               v-for="(img, idx) in getImages('Shipping Unit')" 
               :key="idx" 
               :src="Helper.GetImageUrl(img)" 
               alt="Shipping Logo"
             >
          </div>
        </div>
      </div>

      <!-- Section 4: Footer Bottom -->
      <div class="footer-bottom border-top border-secondary pt-4 text-center">
        <div class="d-flex flex-column align-items-center mb-3">
          <div class="d-flex align-items-center mb-2 flex-wrap justify-content-center">
            <img 
              :src="state.generalImages?.['Certificated'] ? Helper.GetImageUrl(state.generalImages['Certificated']) : 'https://webmedia.com.vn/images/2021/09/logo-da-thong-bao-bo-cong-thuong-mau-xanh.png'" 
              alt="Bo Cong Thuong" 
              style="height: 45px;" 
              class="me-3 mb-2"
            >
            <div class="text-start mb-2">
                <p class="mb-0 fw-bold">HỆ THỐNG CỬA HÀNG HC SHOP</p>
                <p class="mb-0 small text-muted">Giấy chứng nhận đăng ký kinh doanh 41Y8003247</p>
                <p class="mb-0 small text-muted">do Cục Cảnh sát ĐKQL cư trú và DLQG về dân cư. Cấp ngày 11/08/2017</p>
            </div>
          </div>
        </div>
        <p class="small mb-2">Copyright © 2026 Bản quyền website thuộc về HCShop. <span class="bg-info px-1 rounded text-white fw-bold small">PROTECTED DMCA</span></p>
      </div>
    </div>
  </footer>
</template>

<style scoped>
.footer {
  background-color: #000;
  border-top: 2px solid #333;
  font-size: 0.95rem;
}

.text-yellow {
  color: #d4e157 !important; /* Lighter yellow/lime for premium feel */
}

.footer-logo {
  height: 50px;
  width: auto;
  object-fit: contain;
}

.logo-text {
  letter-spacing: 1px;
  text-shadow: 0 0 10px rgba(212, 225, 87, 0.2);
}

.section-title {
  font-weight: 700;
  font-size: 0.95rem;
  letter-spacing: 0.5px;
  color: #d4e157;
  text-transform: uppercase;
}

.title-underline {
  width: 40px;
  height: 2px;
  background-color: #d4e157;
  transition: width 0.3s ease;
}

.col-lg-3:hover .title-underline {
  width: 100%;
}

.list-unstyled li {
  margin-bottom: 12px;
}

.list-unstyled a {
  color: #adb5bd;
  text-decoration: none;
  transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
  display: inline-block;
}

.list-unstyled a:hover {
  color: #d4e157;
  transform: translateX(8px);
}

.social-links a {
  color: #adb5bd;
  text-decoration: none;
  font-size: 0.9rem;
  transition: all 0.3s ease;
  padding: 5px 0;
  display: block;
}

.social-links a:hover {
  color: #fff;
  background: rgba(255,255,255,0.05);
  padding-left: 5px;
  border-radius: 4px;
}

.contact-info li {
  color: #adb5bd;
  margin-bottom: 10px;
}

.partner-box {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.partner-box img {
    width: 100%;
    height: auto;
    object-fit: contain;
    border-radius: 6px;
    filter: grayscale(20%);
    transition: filter 0.3s ease, transform 0.3s ease;
}

.partner-box img:hover {
    filter: grayscale(0%);
    transform: scale(1.02);
}

.footer-bottom {
  font-size: 0.85rem;
  color: #6c757d;
}

@media (max-width: 768px) {
  .footer-header {
    text-align: center;
    justify-content: center;
  }
  .footer-header .d-flex {
    justify-content: center;
  }
  .title-underline {
    margin: 0 auto;
  }
  .section-title {
    text-align: center;
  }
  .list-unstyled {
    text-align: center;
  }
}
</style>
