@param boolean dashboard = false
<div class="story-strip" x-show="kind === 'STORY' && (items.length @if(dashboard)|| $store.nav.permissions.includes('SCHOOL_POST_MANAGE')@endif)" aria-label="استوری‌های مدرسه">
    @if(dashboard)
        <button type="button" class="story-entry story-add" @click="$dispatch('compose-story')" x-show="$store.nav.permissions.includes('SCHOOL_POST_MANAGE')">
            <span class="story-ring" aria-hidden="true">＋</span>
            <span class="story-label">ثبت استوری</span>
        </button>
    @endif
    <template x-for="post in items" :key="post.id">
        <button type="button" class="story-entry" @click="openStory(post)" :title="post.title"
                x-data="{ preview: false }" @pointerenter="preview = true" @focus="preview = true"
                :aria-label="(post.hasVideo ? 'پخش ویدیو ' : 'خواندن استوری ') + post.title">
            @if(dashboard)
                <span class="story-ring" aria-hidden="true">
                    <span x-text="post.hasVideo ? '▶' : post.title.slice(0, 1)"></span>
                    <template x-if="post.hasVideo && preview">
                        <video muted playsinline preload="metadata" tabindex="-1"
                               :src="endpoint() + '/' + post.id + '/video#t=0.1'"
                               @loadeddata="$el.classList.add('is-ready')"></video>
                    </template>
                </span>
            @else
                <span class="story-ring" aria-hidden="true" x-text="post.hasVideo ? '▶' : post.title.slice(0, 1)"></span>
            @endif
            @if(dashboard)
                <span class="story-byline" x-show="storyCards">
                    <span x-text="post.authorName || $store.nav.schoolName"></span>
                    <time :datetime="post.publishedAt" x-text="dateLabel(post.publishedAt)"></time>
                </span>
            @endif
            <span class="story-label is-size-7" dir="auto" x-text="post.title || 'استوری ویدیویی'"></span>
            @if(dashboard)
                <span class="story-caption" dir="auto" x-show="storyCards" x-text="post.body"></span>
            @endif
        </button>
    </template>
</div>

<dialog class="story-viewer" x-ref="storyDialog" aria-labelledby="story-title"
        @close="if (!$event.target.open) closeStory()"
        @keydown.left="if ($event.target.tagName !== 'VIDEO') moveStory(1)"
        @keydown.right="if ($event.target.tagName !== 'VIDEO') moveStory(-1)">
    <div class="story-bars" aria-hidden="true">
        <template x-for="(post, index) in items" :key="post.id">
            <span class="story-track">
                <span :style="{ inlineSize: (index < storyIndex ? 100 : index === storyIndex ? progress * 100 : 0) + '%' }"></span>
            </span>
        </template>
    </div>
    <div class="is-flex is-align-items-center is-justify-content-space-between is-gap-3">
        <div>
            <h2 class="has-text-weight-bold school-posts-text" id="story-title" dir="auto" x-text="activeStory?.title"></h2>
            <p class="is-size-7"><span x-show="activeStory?.authorName" x-text="activeStory?.authorName"></span>
                <span x-text="dateLabel(activeStory?.publishedAt)"></span></p>
        </div>
        <button class="delete is-large" type="button" aria-label="بستن استوری" autofocus @click="closeStory()"></button>
    </div>
    <div class="story-stage" x-ref="storyStage" @touchstart.passive="startStorySwipe($event)"
         @touchcancel.passive="touchStart = null" @touchend.passive="swipeStory($event)">
        <p role="status" x-show="activeStory?.hasVideo && !playbackUrl && !mediaError">در حال دریافت ویدیو…</p>
        <template x-if="playbackUrl && !mediaError">
            <video x-ref="player" :src="playbackUrl" playsinline controls autoplay muted x-init="$el.muted = true"
                   @timeupdate="progress = $el.currentTime / $el.duration || 0" @ended="moveStory(1)"
                   @error="mediaError = 'پخش ویدیو در این مرورگر ممکن نیست.'"></video>
        </template>
        <div x-show="mediaError">
            <p role="alert" x-text="mediaError"></p>
            <button type="button" class="button is-light mt-3" @click="openStory(activeStory)">تلاش دوباره</button>
        </div>
        <p class="school-posts-text school-posts-body" dir="auto" x-show="activeStory?.body"
           x-text="activeStory?.body"></p>
    </div>
    <div class="is-flex is-justify-content-space-between">
        <button class="button is-light" type="button" :disabled="storyIndex <= 0" @click="moveStory(-1)">قبلی</button>
        <button class="button is-light" type="button" @click="moveStory(1)"
                x-text="storyIndex + 1 < items.length ? 'بعدی' : 'پایان'"></button>
    </div>
</dialog>
