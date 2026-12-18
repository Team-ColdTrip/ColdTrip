<script setup>
import travelPhoto from '../assets/login-travel.jpg'
</script>

<template>
    <main class="auth-page">
        <div class="auth-card">
            <section class="auth-intro" aria-labelledby="auth-title">
                <div>
                    <h1 id="auth-title"><slot name="title"/></h1>
                    <p><slot name="description"/></p>
                </div>
                <img :src="travelPhoto" alt="기내 테이블 위 의료용 보냉 파우치와 여권" width="320" height="240">
            </section>
            <section class="auth-content" :aria-label="$route.name === 'account' ? '계정 관리' : '로그인 및 회원가입'">
                <slot/>
            </section>
        </div>
    </main>
</template>
