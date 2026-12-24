<script setup>
import { useId } from 'vue'

const uid = useId().replace(/[^a-zA-Z0-9_-]/g, '')
const gBlue = `g-blue-${uid}`
const gViolet = `g-violet-${uid}`
const gPink = `g-pink-${uid}`
const glow = `glow-${uid}`
</script>

<template>
  <!-- iOS 风玻璃球体与光晕装饰（纯 SVG，无外部资源） -->
  <svg viewBox="0 0 320 240" fill="none" aria-hidden="true" focusable="false" class="geometry-art">
    <defs>
      <linearGradient :id="gBlue" x1="70" y1="50" x2="230" y2="220" gradientUnits="userSpaceOnUse">
        <stop stop-color="#8fd0ff" />
        <stop offset="0.55" stop-color="#3d9bff" />
        <stop offset="1" stop-color="#007aff" />
      </linearGradient>
      <linearGradient :id="gViolet" x1="160" y1="30" x2="270" y2="150" gradientUnits="userSpaceOnUse">
        <stop stop-color="#e4c6ff" />
        <stop offset="0.6" stop-color="#c488f5" />
        <stop offset="1" stop-color="#af52de" />
      </linearGradient>
      <linearGradient :id="gPink" x1="170" y1="140" x2="280" y2="220" gradientUnits="userSpaceOnUse">
        <stop stop-color="#ffc2cf" />
        <stop offset="1" stop-color="#ff2d55" />
      </linearGradient>
      <radialGradient :id="glow" cx="0" cy="0" r="1" gradientUnits="userSpaceOnUse" gradientTransform="translate(150 130) rotate(90) scale(130)">
        <stop stop-color="#7cc4ff" stop-opacity="0.45" />
        <stop offset="1" stop-color="#7cc4ff" stop-opacity="0" />
      </radialGradient>
    </defs>

    <circle cx="150" cy="130" r="128" :fill="`url(#${glow})`" />
    <circle cx="206" cy="86" r="58" :fill="`url(#${gViolet})`" fill-opacity="0.92" />
    <circle cx="118" cy="140" r="72" :fill="`url(#${gBlue})`" fill-opacity="0.94" />
    <circle cx="128" cy="128" r="78" stroke="rgba(255,255,255,0.55)" stroke-width="1.2" />
    <circle cx="206" cy="86" r="58" stroke="rgba(255,255,255,0.45)" stroke-width="1.2" />
    <circle cx="252" cy="178" r="20" :fill="`url(#${gPink})`" fill-opacity="0.9" />
    <circle cx="252" cy="178" r="20" stroke="rgba(255,255,255,0.5)" stroke-width="1" />
    <circle cx="66" cy="196" r="9" fill="#ffcc00" fill-opacity="0.9" />
    <circle cx="78" cy="62" r="5" fill="rgba(255,255,255,0.7)" />
    <circle cx="274" cy="52" r="4" fill="rgba(255,255,255,0.65)" />
    <path d="M52 148c26-38 62-52 104-42 34 8 60 4 96-20" stroke="rgba(255,255,255,0.6)" stroke-width="1.4" stroke-linecap="round" />
    <path d="M46 170c30-36 66-46 104-38 32 7 58 4 92-16" stroke="rgba(255,255,255,0.28)" stroke-width="1.2" stroke-linecap="round" />
  </svg>
</template>

<style scoped>
.geometry-art {
  display: block;
  width: 100%;
  height: auto;
  pointer-events: none;
  filter: drop-shadow(0 24px 36px rgba(0, 122, 255, 0.18));
}
</style>
