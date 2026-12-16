import { createRouter, createWebHistory } from 'vue-router'
import DevelopmentHomeView from '../DevelopmentHomeView.vue'
import RoutePlaceholderView from '../views/RoutePlaceholderView.vue'

// 아직 구현하지 않은 페이지는 같은 화면에 제목만 바꿔 표시한다.
function placeholder(path, title) {
    return { path, component: RoutePlaceholderView, props: { title } }
}

export default createRouter({
    history: createWebHistory(),
    routes: [
        { path: '/', component: DevelopmentHomeView },
        placeholder('/login', '로그인 · 회원가입'),
        placeholder('/explore', '여행 안전 체크 · 동선 편집'),
        {
            path: '/simulator',
            component: () => import('../views/SimulatorView.vue'),
        },
        { path: '/my-trips', component: () => import('../views/MyTripsView.vue') },
        placeholder('/hotplaces', '핫플레이스 · 현장 후기'),
        placeholder('/places/:placeId', '장소 상세 · 후기'),
        placeholder('/notices', '공지사항'),
        placeholder('/community', '공유게시판'),
    ],
})
