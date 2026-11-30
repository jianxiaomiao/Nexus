<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ArrowLeft, ArrowRight, Close, FullScreen } from '@element-plus/icons-vue'
import applicationsShot from '@/assets/showcase/applications.webp'
import playgroundShot from '@/assets/showcase/playground.webp'
import applicationDetailShot from '@/assets/showcase/application-detail.webp'
import shortLinksShot from '@/assets/showcase/short-links.webp'
import usageAnalyticsShot from '@/assets/showcase/usage-analytics.webp'

interface ShowcaseSlide {
  key: string
  title: string
  url: string
  summary: string
  highlights: string[]
  image: string
  alt: string
}

const slides: ShowcaseSlide[] = [
  {
    key: 'applications',
    title: 'Applications 应用空间与 30 天周期配额总览',
    url: 'https://nexus.myxiaomiao.com/applications',
    summary: '统一管理多个业务应用，实时查看周期配额消耗进度、剩余额度与恢复时间（UTC+8 北京时间口径）。',
    highlights: ['多应用上限治理', '30 天周期配额进度', '实时运行状态控制'],
    image: applicationsShot,
    alt: 'Nexus Applications 应用与周期配额总览实机界面',
  },
  {
    key: 'playground',
    title: '内置在线 API 调试台，所见即所得验证开放能力',
    url: 'https://nexus.myxiaomiao.com/playground',
    summary: '覆盖 UUID、Hash、短链接、网页正文提取与异步网页截图五大开放接口，直接返回真实响应与耗时。',
    highlights: ['五大开放接口即点即测', '真实状态码与毫秒耗时', '正文预览 / 纯文本 / JSON 切换'],
    image: playgroundShot,
    alt: 'Nexus 在线 API 调试台网页正文提取实机响应界面',
  },
  {
    key: 'api-keys',
    title: '人机身份严格分离的 API Key 生命周期管理',
    url: 'https://nexus.myxiaomiao.com/applications/101',
    summary: '为同一应用签发多枚独立 Key，支持掩码预览、状态启停、平滑轮换与配套 Webhook 回调管理。',
    highlights: ['Key 一次性明文展示', '支持平滑轮换与吊销', '应用级 Webhook 回调配置'],
    image: applicationDetailShot,
    alt: 'Nexus 应用详情与 API Keys 凭证治理实机界面',
  },
  {
    key: 'short-links',
    title: '按 API Key 隔离的短链接生成与跳转管控',
    url: 'https://nexus.myxiaomiao.com/short-links',
    summary: '按 Application 与 API Key 维度检索短链，一键复制公开短地址、控制可跳转状态与到期时间。',
    highlights: ['按 Key 隔离短链资产', '实时启用 / 禁用跳转', '到期时间与一键复制'],
    image: shortLinksShot,
    alt: 'Nexus 短链接管理中心实机界面',
  },
  {
    key: 'usage',
    title: '多维调用统计与细粒度请求明细洞察',
    url: 'https://nexus.myxiaomiao.com/applications/101/keys/501',
    summary: '按日/近 7 天/近 30 天维度掌握每枚 API Key 的累计调用、接口分布与响应状态事件。',
    highlights: ['累计与周期用量对比', 'UTC+8 日维度统计口径', '按接口与状态码排查'],
    image: usageAnalyticsShot,
    alt: 'Nexus API Key 调用统计与用量分析实机界面',
  },
]

const activeIndex = ref(0)
const lightboxOpen = ref(false)
let touchStartX = 0

const currentSlide = computed<ShowcaseSlide>(() => slides[activeIndex.value] ?? slides[0]!)

function stepSlide(delta: number) {
  activeIndex.value = (activeIndex.value + delta + slides.length) % slides.length
}

function onTouchStart(event: TouchEvent) {
  touchStartX = event.touches[0]?.clientX ?? 0
}

function onTouchEnd(event: TouchEvent) {
  const endX = event.changedTouches[0]?.clientX ?? 0
  const diff = endX - touchStartX
  if (Math.abs(diff) > 42) {
    stepSlide(diff < 0 ? 1 : -1)
  }
}

function openLightbox() {
  lightboxOpen.value = true
}

function closeLightbox() {
  lightboxOpen.value = false
}

function handleKeydown(event: KeyboardEvent) {
  if (!lightboxOpen.value) return
  if (event.key === 'Escape') {
    closeLightbox()
  } else if (event.key === 'ArrowLeft') {
    stepSlide(-1)
  } else if (event.key === 'ArrowRight') {
    stepSlide(1)
  }
}

onMounted(() => window.addEventListener('keydown', handleKeydown))
onUnmounted(() => window.removeEventListener('keydown', handleKeydown))
</script>

<template>
  <section id="showcase" class="content-section showcase-section" aria-label="Nexus 实机界面演示">
    <div class="showcase-head">
      <div class="section-head">
        <p class="eyebrow">Live Interface Showcase · 实机界面演示</p>
        <h2>真实控制台界面，一目了然的开发体验</h2>
        <p>以下均为 Nexus 控制台真实运行界面实拍，点击左右箭头切换场景，点击画面可放大查看全尺寸细节。</p>
      </div>
      <div class="showcase-counter" aria-live="polite">
        <span class="counter-badge">
          {{ String(activeIndex + 1).padStart(2, '0') }} / {{ String(slides.length).padStart(2, '0') }}
        </span>
        <button type="button" class="nav-circle" aria-label="上一张演示图" @click="stepSlide(-1)">
          <el-icon aria-hidden="true"><ArrowLeft /></el-icon>
        </button>
        <button type="button" class="nav-circle" aria-label="下一张演示图" @click="stepSlide(1)">
          <el-icon aria-hidden="true"><ArrowRight /></el-icon>
        </button>
      </div>
    </div>

    <div class="showcase-stage">
      <div class="browser-chrome">
        <div class="browser-dots" aria-hidden="true">
          <span />
          <span />
          <span />
        </div>
        <div class="browser-url">
          <span class="live-dot" aria-hidden="true" />
          <code>{{ currentSlide.url }}</code>
        </div>
        <button type="button" class="zoom-trigger" @click="openLightbox">
          <el-icon aria-hidden="true"><FullScreen /></el-icon>
          <span>全屏预览</span>
        </button>
      </div>

      <button
        type="button"
        class="browser-viewport"
        :aria-label="`放大查看：${currentSlide.title}`"
        @click="openLightbox"
        @touchstart.passive="onTouchStart"
        @touchend.passive="onTouchEnd"
      >
        <Transition name="shot-fade" mode="out-in">
          <img
            :key="currentSlide.key"
            :src="currentSlide.image"
            :alt="currentSlide.alt"
            class="viewport-img"
            width="1360"
            height="840"
            decoding="async"
          />
        </Transition>
        <span class="viewport-hover-pill">
          <el-icon aria-hidden="true"><FullScreen /></el-icon>
          点击放大查看高清实机界面
        </span>
      </button>

      <div class="showcase-caption">
        <div class="caption-copy">
          <h3>{{ currentSlide.title }}</h3>
          <p>{{ currentSlide.summary }}</p>
        </div>
        <ul class="caption-chips" aria-label="当前界面亮点">
          <li v-for="item in currentSlide.highlights" :key="item">{{ item }}</li>
        </ul>
      </div>
    </div>

    <Teleport to="body">
      <div
        v-if="lightboxOpen"
        class="showcase-lightbox"
        role="dialog"
        aria-modal="true"
        :aria-label="currentSlide.title"
        @click.self="closeLightbox"
      >
        <div class="lightbox-panel">
          <header class="lightbox-header">
            <div class="lightbox-title-group">
              <strong>{{ currentSlide.title }}</strong>
              <code>{{ currentSlide.url }}</code>
            </div>
            <div class="lightbox-actions">
              <button type="button" class="lightbox-btn" aria-label="上一张" @click="stepSlide(-1)">
                <el-icon aria-hidden="true"><ArrowLeft /></el-icon>
              </button>
              <span class="lightbox-count">
                {{ String(activeIndex + 1).padStart(2, '0') }} / {{ String(slides.length).padStart(2, '0') }}
              </span>
              <button type="button" class="lightbox-btn" aria-label="下一张" @click="stepSlide(1)">
                <el-icon aria-hidden="true"><ArrowRight /></el-icon>
              </button>
              <button type="button" class="lightbox-btn lightbox-close" aria-label="关闭预览" @click="closeLightbox">
                <el-icon aria-hidden="true"><Close /></el-icon>
              </button>
            </div>
          </header>
          <div class="lightbox-body">
            <img :src="currentSlide.image" :alt="currentSlide.alt" class="lightbox-img" />
          </div>
          <footer class="lightbox-footer">
            <p>{{ currentSlide.summary }}</p>
            <div class="lightbox-chips">
              <span v-for="item in currentSlide.highlights" :key="item">{{ item }}</span>
            </div>
          </footer>
        </div>
      </div>
    </Teleport>
  </section>
</template>

<style scoped>
.showcase-section {
  gap: 20px;
  scroll-margin-top: 88px;
}

.showcase-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px 20px;
  flex-wrap: wrap;
}

.eyebrow {
  margin: 0 0 8px;
  font-size: 13px;
  font-weight: 600;
  color: #247b70;
  letter-spacing: 0.02em;
}

.section-head h2 {
  margin: 0 0 8px;
  font-size: clamp(24px, 3vw, 32px);
  letter-spacing: -0.02em;
}

.section-head p:last-child {
  margin: 0;
  color: var(--nexus-muted, #5c635e);
  max-width: 680px;
  line-height: 1.65;
}

.showcase-counter {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.counter-badge {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 13px;
  font-weight: 600;
  color: #1f665d;
  padding: 6px 12px;
  border-radius: 999px;
  background: rgba(36, 123, 112, 0.1);
}

.nav-circle {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 1px solid rgba(31, 36, 33, 0.14);
  background: rgba(255, 255, 255, 0.85);
  color: #1f2421;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.18s ease;
}

.nav-circle:hover {
  border-color: #247b70;
  color: #247b70;
  transform: translateY(-1px);
}

.showcase-stage {
  background: rgba(255, 255, 255, 0.88);
  border: 1px solid rgba(31, 36, 33, 0.1);
  border-radius: 22px;
  overflow: hidden;
  box-shadow: 0 24px 60px rgba(28, 43, 38, 0.11);
}

.browser-chrome {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 18px;
  background: linear-gradient(180deg, #f6f3ea, #efeae0);
  border-bottom: 1px solid rgba(31, 36, 33, 0.08);
}

.browser-dots {
  display: inline-flex;
  gap: 7px;
  flex-shrink: 0;
}

.browser-dots span {
  width: 11px;
  height: 11px;
  border-radius: 50%;
  background: rgba(31, 36, 33, 0.18);
}

.browser-dots span:nth-child(1) { background: #e88378; }
.browser-dots span:nth-child(2) { background: #e8be68; }
.browser-dots span:nth-child(3) { background: #6ec287; }

.browser-url {
  flex: 1;
  max-width: 520px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 5px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.85);
  border: 1px solid rgba(31, 36, 33, 0.08);
  overflow: hidden;
}

.live-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #247b70;
  flex-shrink: 0;
}

.browser-url code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  color: #3f4b45;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.zoom-trigger {
  border: 1px solid rgba(36, 123, 112, 0.28);
  background: rgba(255, 255, 255, 0.9);
  color: #1f665d;
  border-radius: 9px;
  padding: 6px 12px;
  font-size: 12.5px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  cursor: pointer;
  flex-shrink: 0;
  transition: all 0.16s ease;
}

.zoom-trigger:hover {
  background: #247b70;
  color: #ffffff;
  border-color: #247b70;
}

.browser-viewport {
  position: relative;
  display: block;
  width: 100%;
  aspect-ratio: 1360 / 840;
  padding: 0;
  border: 0;
  background: #e9ece6;
  cursor: zoom-in;
  overflow: hidden;
}

.viewport-img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: top center;
}

.viewport-hover-pill {
  position: absolute;
  right: 18px;
  bottom: 18px;
  padding: 8px 14px;
  border-radius: 999px;
  background: rgba(20, 34, 30, 0.82);
  color: #eef7f3;
  font-size: 12.5px;
  font-weight: 550;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  opacity: 0;
  transform: translateY(6px);
  transition: all 0.2s ease;
  backdrop-filter: blur(8px);
}

.browser-viewport:hover .viewport-hover-pill,
.browser-viewport:focus-visible .viewport-hover-pill {
  opacity: 1;
  transform: translateY(0);
}

.shot-fade-enter-active,
.shot-fade-leave-active {
  transition: opacity 0.2s ease;
}

.shot-fade-enter-from,
.shot-fade-leave-to {
  opacity: 0;
}

.showcase-caption {
  padding: 20px 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
  background: rgba(250, 248, 242, 0.92);
  border-top: 1px solid rgba(31, 36, 33, 0.08);
}

.caption-copy h3 {
  margin: 0 0 6px;
  font-size: 18px;
  color: #1c2420;
}

.caption-copy p {
  margin: 0;
  font-size: 14px;
  line-height: 1.6;
  color: var(--nexus-muted, #5c635e);
  max-width: 640px;
}

.caption-chips {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.caption-chips li {
  font-size: 12.5px;
  font-weight: 550;
  padding: 5px 12px;
  border-radius: 999px;
  background: rgba(36, 123, 112, 0.1);
  color: #1d645b;
}

.showcase-lightbox {
  position: fixed;
  inset: 0;
  z-index: 2000;
  background: rgba(16, 25, 22, 0.82);
  backdrop-filter: blur(8px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

.lightbox-panel {
  width: min(1240px, 100%);
  max-height: 92dvh;
  background: #faf7f0;
  border-radius: 20px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  box-shadow: 0 32px 80px rgba(0, 0, 0, 0.42);
}

.lightbox-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 20px;
  border-bottom: 1px solid rgba(31, 36, 33, 0.08);
  background: #f3eee2;
}

.lightbox-title-group {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.lightbox-title-group strong {
  font-size: 15px;
  color: #1b2420;
}

.lightbox-title-group code {
  font-size: 12px;
  color: #4f5e57;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}

.lightbox-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.lightbox-count {
  font-size: 12.5px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  color: #3f4e48;
  min-width: 48px;
  text-align: center;
}

.lightbox-btn {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  border: 1px solid rgba(31, 36, 33, 0.14);
  background: #ffffff;
  color: #1f2421;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.lightbox-btn:hover {
  border-color: #247b70;
  color: #247b70;
}

.lightbox-close {
  background: #1f2b27;
  border-color: #1f2b27;
  color: #ffffff;
}

.lightbox-close:hover {
  background: #247b70;
  border-color: #247b70;
  color: #ffffff;
}

.lightbox-body {
  overflow: auto;
  background: #e6eae3;
  display: flex;
  justify-content: center;
}

.lightbox-img {
  display: block;
  max-width: 100%;
  max-height: 70dvh;
  width: auto;
  height: auto;
  object-fit: contain;
}

.lightbox-footer {
  padding: 14px 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  border-top: 1px solid rgba(31, 36, 33, 0.08);
  background: #faf7f0;
}

.lightbox-footer p {
  margin: 0;
  font-size: 13.5px;
  color: #4f5c56;
}

.lightbox-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.lightbox-chips span {
  font-size: 12px;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(36, 123, 112, 0.1);
  color: #1f665d;
}

@media (max-width: 960px) {
  .zoom-trigger span {
    display: none;
  }
}

@media (max-width: 600px) {
  .browser-chrome {
    padding: 10px 12px;
  }

  .showcase-caption {
    padding: 16px;
  }

  .showcase-lightbox {
    padding: 12px;
  }
}
</style>
