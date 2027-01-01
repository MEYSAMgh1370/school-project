@param boolean storyOnly = false
<form class="box" id="school-post-form" @submit.prevent="publishPost()" aria-labelledby="post-form-title"
      :aria-busy="busy === 'publish'" novalidate>
    <h2 class="title is-5" id="post-form-title">@if(storyOnly)محتوای استوری@else پیام تازه@endif</h2>
    @if(!storyOnly)
    <div class="field">
        <label class="label" for="school-post-kind">نوع پیام</label>
        <div class="control">
            <div class="select" :class="{ 'is-danger': fieldErrors.kind }">
                <select id="school-post-kind" x-model="draft.kind" @change="chooseVideo(null)" :aria-invalid="Boolean(fieldErrors.kind)"
                        :disabled="busy === 'publish'" aria-describedby="school-post-kind-error">
                    <option value="ANNOUNCEMENT">اطلاعیه</option>
                    <option value="STORY">استوری</option>
                </select>
            </div>
        </div>
        <p class="help is-danger" id="school-post-kind-error" x-show="fieldErrors.kind" x-text="fieldErrors.kind"></p>
        <p class="help" x-show="draft.kind === 'STORY'">استوری ۲۴ ساعت پس از انتشار از فهرست برداشته می‌شود.</p>
    </div>
    @endif
    <div class="field">
        <div x-show="draft.kind === 'STORY'" class="mb-4">
            <label class="label" for="school-post-video">ویدیو (اختیاری)</label>
            <input id="school-post-video" type="file" accept="video/mp4,.mp4" x-ref="videoInput"
                   @change="chooseVideo($event.target.files[0])" :disabled="busy === 'publish'"
                   :aria-invalid="Boolean(fieldErrors.video)" aria-describedby="video-help video-error">
            <p id="video-help" class="help">فایل MP4 تا ۶ مگابایت. برای استوری متنی، فایل انتخاب نکنید.</p>
            <p id="video-error" class="help is-danger" x-text="fieldErrors.video"></p>
            @if(!storyOnly)
            <template x-if="previewUrl">
                <video class="story-preview mt-3" :src="previewUrl" controls playsinline preload="metadata"></video>
            </template>
            @endif
            <button class="button is-light mt-2" type="button" x-show="videoFile" :disabled="busy === 'publish'"
                    @click="chooseVideo(null)">حذف ویدیو</button>
        </div>
        <label class="label" for="school-post-title">عنوان <span x-show="videoFile">(اختیاری)</span></label>
        <div class="control">
            <input class="input" id="school-post-title" name="title" x-model="draft.title" dir="auto" :required="!videoFile" maxlength="120"
                   :class="{ 'is-danger': fieldErrors.title }" :aria-invalid="Boolean(fieldErrors.title)"
                   :disabled="busy === 'publish'" aria-describedby="school-post-title-error">
        </div>
        <p class="help is-danger" id="school-post-title-error" x-show="fieldErrors.title" x-text="fieldErrors.title"></p>
    </div>
    <div class="field">
        <label class="label" for="school-post-body" x-text="videoFile ? 'توضیح ویدیو (اختیاری)' : 'متن پیام'"></label>
        <div class="control">
            <textarea class="textarea" id="school-post-body" name="body" x-model="draft.body" rows="4" dir="auto"
                      :required="!videoFile" :maxlength="bodyLimit" :class="{ 'is-danger': fieldErrors.body }"
                      :aria-invalid="Boolean(fieldErrors.body)" :disabled="busy === 'publish'"
                      aria-describedby="school-post-body-error"></textarea>
        </div>
        <p class="help is-danger" id="school-post-body-error" x-show="fieldErrors.body" x-text="fieldErrors.body"></p>
    </div>
    <div class="field">
        <label class="label" for="school-post-audience">گیرندگان</label>
        <div class="control">
            <div class="select" :class="{ 'is-danger': fieldErrors.audience }">
                <select id="school-post-audience" x-model="draft.audience" required
                        :aria-invalid="Boolean(fieldErrors.audience)" :disabled="busy === 'publish'"
                        aria-describedby="school-post-audience-error">
                    <option value="" disabled>گیرندگان را انتخاب کنید</option>
                    <option value="ALL">همهٔ اعضای مدرسه</option>
                    <option value="ROLES">اعضایی با نقش‌های مشخص</option>
                </select>
            </div>
        </div>
        <p class="help is-danger" id="school-post-audience-error" x-show="fieldErrors.audience"
           x-text="fieldErrors.audience"></p>
    </div>
    <fieldset class="field" x-show="draft.audience === 'ROLES'" :aria-invalid="Boolean(fieldErrors.roleCodes)"
              :disabled="busy === 'publish'" aria-describedby="school-post-roles-error">
        <legend class="label">نقش‌های گیرنده</legend>
        <div class="school-posts-roles">
            <template x-for="role in availableRoles" :key="role.code">
                <label class="checkbox school-posts-role">
                    <input type="checkbox" :value="role.code" x-model="draft.roleCodes">
                    <span dir="auto" x-text="role.displayName"></span>
                </label>
            </template>
        </div>
        <p class="help is-danger" id="school-post-roles-error" x-show="fieldErrors.roleCodes" x-text="fieldErrors.roleCodes"></p>
    </fieldset>
    @if(!storyOnly)
    <button class="button is-primary is-fullwidth is-hidden-tablet" type="submit"
            :class="{ 'is-loading': busy === 'publish' }" :disabled="busy !== null">
        انتشار
    </button>
    @endif
</form>
