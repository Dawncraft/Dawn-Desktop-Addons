/*
 * Copyright(c) Live2D Inc. All rights reserved.
 *
 * Use of this source code is governed by the Live2D Open Software license
 * that can be found at http://live2d.com/eula/live2d-open-software-license-agreement_en.html.
 */

package com.live2d.sdk.cubism.framework.rendering;

import static com.live2d.sdk.cubism.framework.CubismFramework.VERTEX_OFFSET;
import static com.live2d.sdk.cubism.framework.CubismFramework.VERTEX_STEP;
import static com.live2d.sdk.cubism.framework.utils.CubismDebug.cubismLogError;

import com.live2d.sdk.cubism.framework.math.CubismMatrix44;
import com.live2d.sdk.cubism.framework.math.CubismVector2;
import com.live2d.sdk.cubism.framework.model.CubismModel;
import com.live2d.sdk.cubism.framework.model.PartChildDrawObjects;
import com.live2d.sdk.cubism.framework.type.csmRectF;

import java.io.Closeable;
import java.util.ArrayList;
import java.util.List;

/**
 * クリッピングマネージャーの抽象骨格クラス
 *
 * @param <T_ClippingContext> ACubismClippingContextを継承した型
 * @param <T_RenderTarget>  CubismRenderTarget型
 */
public abstract class ACubismClippingManager<
    T_ClippingContext extends ACubismClippingContext,
    T_RenderTarget
    > implements Closeable, ICubismClippingManager {
    /**
     * コンストラクタ
     */
    public ACubismClippingManager() {
        CubismRenderer.CubismTextureColor tmp = new CubismRenderer.CubismTextureColor();
        tmp.r = 1.0f;
        tmp.g = 0.0f;
        tmp.b = 0.0f;
        tmp.a = 0.0f;
        channelColors.add(tmp);

        tmp = new CubismRenderer.CubismTextureColor();
        tmp.r = 0.0f;
        tmp.g = 1.0f;
        tmp.b = 0.0f;
        tmp.a = 0.0f;
        channelColors.add(tmp);

        tmp = new CubismRenderer.CubismTextureColor();
        tmp.r = 0.0f;
        tmp.g = 0.0f;
        tmp.b = 1.0f;
        tmp.a = 0.0f;
        channelColors.add(tmp);

        tmp = new CubismRenderer.CubismTextureColor();
        tmp.r = 0.0f;
        tmp.g = 0.0f;
        tmp.b = 0.0f;
        tmp.a = 1.0f;
        channelColors.add(tmp);
    }

    @Override
    public void close() {
        clippingContextListForMask.clear();
        clippingContextListForDraw.clear();
        clippingContextListForOffscreen.clear();

        channelColors.clear();

        if (clearedMaskBufferFlags != null) {
            clearedMaskBufferFlags = null;
        }
    }

    @Override
    public void initialize(
        CubismRenderer.RendererType type,
        CubismModel model,
        int maskBufferCount,
        CubismRenderer.DrawableObjectType drawableObjectType
    ) {
        renderTextureCount = maskBufferCount;

        // レンダーテクスチャのクリアフラグの配列の初期化
        clearedMaskBufferFlags = new boolean[renderTextureCount];

        int objectCount = 0;        //オブジェクトの数
        int[][] objectMasks;        // オブジェクトをマスクするオブジェクトのインデックスのリスト
        int[] objectMaskCounts;     //オブジェクトをマスクするオブジェクトの数
        List<T_ClippingContext> objectClippingContextList;

        switch (drawableObjectType) {
            case DRAWABLE:
            default:
                objectCount = model.getDrawableCount();
                objectMasks = model.getDrawableMasks();
                objectMaskCounts = model.getDrawableMaskCounts();
                objectClippingContextList = clippingContextListForDraw;
                break;
            case OFFSCREEN:
                objectCount = model.getOffscreenCount();
                objectMasks = model.getOffscreenMasks();
                objectMaskCounts = model.getOffscreenMaskCounts();
                objectClippingContextList = clippingContextListForOffscreen;
                break;
        }

        // クリッピングマスクを使う描画オブジェクトを全て登録する。
        // クリッピングマスクは、通常数個程度に限定して使うものとする。
        for (int i = 0; i < objectCount; i++) {
            if (objectMaskCounts[i] <= 0) {
                // クリッピングマスクが使用されていない描画オブジェクト（多くの場合使用しない）
                objectClippingContextList.add(null);
                continue;
            }

            // 既にあるClipContextと同じかチェックする。
            T_ClippingContext cc = findSameClip(objectMasks[i], objectMaskCounts[i]);
            if (cc == null) {
                // 同一のマスクが存在していない場合は生成する。
                cc = (T_ClippingContext) ACubismClippingContext.createClippingContext(
                    type,
                    this,
                    objectMasks[i],
                    objectMaskCounts[i]
                );

                clippingContextListForMask.add(cc);
            }

            switch (drawableObjectType) {
                case DRAWABLE:
                default:
                     cc.addClippedDrawable(i);
                    break;
                case OFFSCREEN:
                    cc.addClippedOffscreen(i);
                    break;
            }

            objectClippingContextList.add(cc);
        }
    }

    @Override
    public void setupMatrixForHighPrecision(
        CubismModel model,
        boolean isRightHanded,
        CubismRenderer.DrawableObjectType drawableObjectType,
        final CubismMatrix44 mvp
    ) {
        // 全てのクリッピングを用意する。
        // 同じクリップ（複数の場合はまとめて1つのクリップ）を使う場合は1度だけ設定する。
        int usingClipCount = 0;
        for (int clipIndex = 0; clipIndex < clippingContextListForMask.size(); clipIndex++) {
            // 1つのクリッピングマスクに関して
            T_ClippingContext cc = clippingContextListForMask.get(clipIndex);

            // Resolve the indices of the masked Drawables.
            final List<Integer> clippedDrawableIndices = resolveClippedDrawableIndices(model, cc, drawableObjectType);

            // HighPrecisionMask does not split the mask buffer, so the rectangle is based on the mask Drawables.
            if (calcMaskDrawableTotalBounds(model, cc)) {
                // The rectangle is set from the mask Drawables; isUsing depends on the masked Drawables.
                cc.isUsing = hasAnyValidDrawableVertices(model, clippedDrawableIndices);
            } else {
                // If the mask Drawables have no valid vertices, fall back to the rectangle of the masked Drawables.
                applyClippedDrawableBounds(model, cc, clippedDrawableIndices);
            }

            if (cc.isUsing) {
                usingClipCount++;   // 使用中としてカウント
            }
        }

        // マスク行列作成処理
        if (usingClipCount <= 0) {
            return;     // クリッピングマスクが存在しない場合何もしない。
        }

        setupLayoutBounds(0);

        // サイズがレンダーテクスチャの枚数と合わない場合は合わせる。
        if (clearedMaskBufferFlags.length != renderTextureCount) {
            clearedMaskBufferFlags = new boolean[renderTextureCount];
        }
        // マスクのクリアフラグを毎フレーム開始時に初期化する。
        else {
            for (int i = 0; i < renderTextureCount; i++) {
                clearedMaskBufferFlags[i] = false;
            }
        }

        // 実際にマスクを生成する。
        // 全てのマスクをどのようにレイアウトして描くかを決定し、ClipContext, ClippedDrawContextに記憶する。
        for (int clipIndex = 0; clipIndex < clippingContextListForMask.size(); clipIndex++) {
            // ---- 実際に1つのマスクを描く ----
            T_ClippingContext clipContext = clippingContextListForMask.get(clipIndex);
            csmRectF allClippedDrawRect = clipContext.allClippedDrawRect;   // このマスクを使う、全ての描画オブジェクトの論理座標上の囲み矩形
            csmRectF layoutBoundsOnTex01 = clipContext.layoutBounds;    // このマスクを収める

            final float margin = 0.05f;
            float scaleX, scaleY;
            final float ppu = model.getPixelPerUnit();
            final float maskPixelWidth = clipContext.getClippingManager().getClippingMaskBufferSize().x;
            final float maskPixelHeight = clipContext.getClippingManager().getClippingMaskBufferSize().y;
            final float physicalMaskWidth = layoutBoundsOnTex01.getWidth() * maskPixelWidth;
            final float physicalMaskHeight = layoutBoundsOnTex01.getHeight() * maskPixelHeight;

            tmpBoundsOnModel.setRect(allClippedDrawRect);

            if (tmpBoundsOnModel.getWidth() * ppu > physicalMaskWidth) {
                tmpBoundsOnModel.expand(allClippedDrawRect.getWidth() * margin, 0.0f);
                scaleX = layoutBoundsOnTex01.getWidth() / tmpBoundsOnModel.getWidth();
            } else {
                scaleX = ppu / physicalMaskWidth;
            }

            if (tmpBoundsOnModel.getHeight() * ppu > physicalMaskHeight) {
                tmpBoundsOnModel.expand(0.0f, allClippedDrawRect.getHeight() * margin);
                scaleY = layoutBoundsOnTex01.getHeight() / tmpBoundsOnModel.getHeight();
            } else {
                scaleY = ppu / physicalMaskHeight;
            }

            // マスク生成時に使う行列を求める。
            createMatrixForMask(isRightHanded, layoutBoundsOnTex01, scaleX, scaleY);

            clipContext.matrixForMask.setMatrix(tmpMatrixForMask.getArray());
            clipContext.matrixForDraw.setMatrix(tmpMatrixForDraw.getArray());

            if (drawableObjectType == CubismRenderer.DrawableObjectType.OFFSCREEN) {
                // mvp^-1 * clipContext
                mvp.getInvert(reusableMatrix);
                CubismMatrix44.multiply(
                    reusableMatrix.getArray(),
                    clipContext.matrixForDraw.getArray(),
                    clipContext.matrixForDraw.getArray()
                );
            }
        }
    }

    @Override
    public void setupMatrixForHighPrecision(
        CubismModel model,
        boolean isRightHanded,
        CubismRenderer.DrawableObjectType drawableObjectType
    ) {
        setupMatrixForHighPrecision(model, isRightHanded, drawableObjectType, CubismMatrix44.create());
    }

    @Override
    public void createMatrixForMask(
        boolean isRightHanded,
        csmRectF layoutBoundsOnTex01,
        float scaleX,
        float scaleY
    ) {
        // マスク作成用の行列の計算
        tmpMatrix.loadIdentity();
        {
            // Layout0..1を、-1..1に変換
            tmpMatrix.translateRelative(-1.0f, -1.0f);
            tmpMatrix.scaleRelative(2.0f, 2.0f);

            // view to Layout0..1
            tmpMatrix.translateRelative(
                layoutBoundsOnTex01.getX(),
                layoutBoundsOnTex01.getY()
            );
            tmpMatrix.scaleRelative(scaleX, scaleY);
            tmpMatrix.translateRelative(
                -tmpBoundsOnModel.getX(),
                -tmpBoundsOnModel.getY()
            );
        }
        tmpMatrixForMask.setMatrix(tmpMatrix);

        // 描画用の行列の計算
        tmpMatrix.loadIdentity();
        {
            tmpMatrix.translateRelative(
                layoutBoundsOnTex01.getX(),
                layoutBoundsOnTex01.getY() * ((isRightHanded) ? -1.0f : 1.0f)
            );
            tmpMatrix.scaleRelative(scaleX, scaleY * ((isRightHanded) ? -1.0f : 1.0f));
            tmpMatrix.translateRelative(
                -tmpBoundsOnModel.getX(),
                -tmpBoundsOnModel.getY()
            );
        }
        tmpMatrixForDraw.setMatrix(tmpMatrix);
    }

    @Override
    public void setupLayoutBounds(int usingClipCount) {
        final int useClippingMaskMaxCount = renderTextureCount <= 1
            ? CLIPPING_MASK_MAX_COUNT_ON_DEFAULT
            : CLIPPING_MASK_MAX_COUNT_ON_MULTI_RENDER_TEXTURE * renderTextureCount;

        if (usingClipCount <= 0 || usingClipCount > useClippingMaskMaxCount) {
            if (usingClipCount > useClippingMaskMaxCount) {
                // マスクの制限数の警告を出す
                int count = usingClipCount - useClippingMaskMaxCount;
                cubismLogError(
                    "not supported mask count : %d\n[Details] render texture count: %d\n, mask count : %d",
                    count,
                    renderTextureCount,
                    usingClipCount
                );
            }
            // この場合は一つのマスクターゲットを毎回クリアして使用する
            for (int index = 0; index < clippingContextListForMask.size(); index++) {
                T_ClippingContext cc = clippingContextListForMask.get(index);

                cc.layoutChannelIndex = 0;   // どうせ毎回消すので固定で良い
                cc.layoutBounds.setX(0.0f);
                cc.layoutBounds.setY(0.0f);
                cc.layoutBounds.setWidth(1.0f);
                cc.layoutBounds.setHeight(1.0f);
                cc.bufferIndex = 0;
            }
            return;
        }

        // レンダーテクスチャが1枚なら9分割する（最大36枚）
        final int layoutCountMaxValue = renderTextureCount <= 1 ? 9 : 8;

        // ひとつのRenderTextureを極力いっぱいに使ってマスクをレイアウトする。
        // マスクグループの数が4以下ならRGBA各チャンネルに１つずつマスクを配置し、5以上6以下ならRGBAを2,2,1,1と配置する。
        // NOTE: 1枚に割り当てるマスクの分割数を取りたいため、小数点は切り上げる。
        final int countPerSheetDiv = (usingClipCount + renderTextureCount - 1) / renderTextureCount;     // レンダーテクスチャ1枚あたり何枚割り当てるか
        final int reduceLayoutTextureCount = usingClipCount % renderTextureCount;     // レイアウトの数を1枚減らすレンダーテクスチャの数（この数だけのレンダーテクスチャが対象）。

        // RGBAを順番に使っていく。
        final int divCount = countPerSheetDiv / COLOR_CHANNEL_COUNT;     // 1チャンネルに配置する基本のマスク個数
        final int modCount = countPerSheetDiv % COLOR_CHANNEL_COUNT;     // 余り、この番号のチャンネルまでに1つずつ配分する（インデックスではない）

        // RGBAそれぞれのチャンネルを用意していく(0:R , 1:G , 2:B, 3:A, )
        int curClipIndex = 0;   // 順番に設定していく

        for (int renderTextureIndex = 0; renderTextureIndex < renderTextureCount; renderTextureIndex++) {
            for (int channelIndex = 0; channelIndex < COLOR_CHANNEL_COUNT; channelIndex++) {
                // このチャンネルにレイアウトする数
                // NOTE: レイアウト数 = 1チャンネルに配置する基本のマスク + 余りのマスクを置くチャンネルなら1つ追加
                int layoutCount = divCount + (channelIndex < modCount ? 1 : 0);

                // レイアウトの数を1枚減らす場合にそれを行うチャンネルを決定
                // divが0の時は正常なインデックスの範囲になるように調整
                final int checkChannelIndex = modCount + (divCount < 1 ? -1 : 0);

                // 今回が対象のチャンネルかつ、レイアウトの数を1枚減らすレンダーテクスチャが存在する場合
                if (channelIndex == checkChannelIndex && reduceLayoutTextureCount > 0) {
                    // 現在のレンダーテクスチャが、対象のレンダーテクスチャであればレイアウトの数を1枚減らす。
                    layoutCount -= !(renderTextureIndex < reduceLayoutTextureCount) ? 1 : 0;
                }

                // 分割方法を決定する。
                if (layoutCount == 0) {
                    // 何もしない。
                } else if (layoutCount == 1) {
                    // 全てをそのまま使う。
                    curClipIndex = findUsingClipIndex(curClipIndex);
                    T_ClippingContext cc = clippingContextListForMask.get(curClipIndex++);
                    cc.layoutChannelIndex = channelIndex;
                    csmRectF bounds = cc.layoutBounds;

                    bounds.setX(0.0f);
                    bounds.setY(0.0f);
                    bounds.setWidth(1.0f);
                    bounds.setHeight(1.0f);

                    cc.bufferIndex = renderTextureIndex;
                } else if (layoutCount == 2) {
                    for (int i = 0; i < layoutCount; i++) {
                        final int xpos = i % 2;

                        curClipIndex = findUsingClipIndex(curClipIndex);
                        T_ClippingContext cc = clippingContextListForMask.get(curClipIndex++);
                        cc.layoutChannelIndex = channelIndex;
                        csmRectF bounds = cc.layoutBounds;

                        // UVを2つに分解して使う
                        bounds.setX(xpos * 0.5f);
                        bounds.setY(0.0f);
                        bounds.setWidth(0.5f);
                        bounds.setHeight(1.0f);

                        cc.bufferIndex = renderTextureIndex;
                    }
                } else if (layoutCount <= 4) {
                    // 4分割して使う
                    for (int i = 0; i < layoutCount; i++) {
                        final int xpos = i % 2;
                        final int ypos = i / 2;

                        curClipIndex = findUsingClipIndex(curClipIndex);
                        T_ClippingContext cc = clippingContextListForMask.get(curClipIndex++);
                        cc.layoutChannelIndex = channelIndex;
                        csmRectF bounds = cc.layoutBounds;

                        bounds.setX(xpos * 0.5f);
                        bounds.setY(ypos * 0.5f);
                        bounds.setWidth(0.5f);
                        bounds.setHeight(0.5f);

                        cc.bufferIndex = renderTextureIndex;
                    }
                } else if (layoutCount <= layoutCountMaxValue) {
                    // 9分割して使う
                    for (int i = 0; i < layoutCount; i++) {
                        final int xpos = i % 3;
                        final int ypos = i / 3;

                        curClipIndex = findUsingClipIndex(curClipIndex);
                        T_ClippingContext cc = clippingContextListForMask.get(curClipIndex++);
                        cc.layoutChannelIndex = channelIndex;
                        csmRectF bounds = cc.layoutBounds;

                        bounds.setX(xpos / 3.0f);
                        bounds.setY(ypos / 3.0f);
                        bounds.setWidth(1.0f / 3.0f);
                        bounds.setHeight(1.0f / 3.0f);

                        cc.bufferIndex = renderTextureIndex;
                    }
                }
                // マスクの制限枚数を超えた場合の処理
                else {
                    int count = usingClipCount - useClippingMaskMaxCount;
                    cubismLogError(
                        "not supported mask count : %d\n[Details] render texture count: %d\n, mask count : %d",
                        count,
                        renderTextureCount,
                        usingClipCount
                    );

                    // 開発モードの場合は停止させる。
                    assert false;

                    // 引き続き実行する場合、 SetupShaderProgramでオーバーアクセスが発生するので仕方なく適当に入れておく。
                    // もちろん描画結果はろくなことにならない。
                    for (int i = 0; i < layoutCount; i++) {
                        curClipIndex = findUsingClipIndex(curClipIndex);
                        T_ClippingContext cc = clippingContextListForMask.get(curClipIndex++);
                        cc.layoutChannelIndex = 0;

                        csmRectF bounds = cc.layoutBounds;
                        bounds.setX(0.0f);
                        bounds.setY(0.0f);
                        bounds.setWidth(1.0f);
                        bounds.setHeight(1.0f);

                        cc.bufferIndex = 0;
                    }
                }
            }
        }
    }

    @Override
    public CubismVector2 getClippingMaskBufferSize() {
        return clippingMaskBufferSize;
    }

    @Override
    public void setClippingMaskBufferSize(float width, float height) {
        clippingMaskBufferSize.set(width, height);
    }

    @Override
    public int getRenderTextureCount() {
        return renderTextureCount;
    }

    @Override
    public CubismRenderer.CubismTextureColor getChannelFlagAsColor(int channelIndex) {
        return channelColors.get(channelIndex);
    }

    /**
     * 既にマスクを作っているかを確認する。
     * 作っているようであれば該当するクリッピングマスクのインスタンスを返す。
     * 作っていなければnullを返す。
     *
     * @param drawableMasks      描画オブジェクトをマスクする描画オブジェクトのリスト
     * @param drawableMaskCounts 描画オブジェクトをマスクする描画オブジェクトの数
     * @return 該当するクリッピングマスクが存在すればインスタンスを返し、なければnullを返す。
     */
    public T_ClippingContext findSameClip(int[] drawableMasks, int drawableMaskCounts) {
        // 作成済みClippingContextと一致するか確認
        for (int i = 0; i < clippingContextListForMask.size(); i++) {
            T_ClippingContext clipContext = clippingContextListForMask.get(i);

            final int count = clipContext.clippingIdCount;
            if (count != drawableMaskCounts) {
                // 個数が違う場合は別物
                continue;
            }
            int sameCount = 0;

            // 同じIDを持つか確認。配列の数が同じなので、一致した個数が同じなら同じ物を持つとする。
            for (int j = 0; j < count; j++) {
                final int clipId = clipContext.clippingIdList[j];
                for (int k = 0; k < count; k++) {
                    if (drawableMasks[k] == clipId) {
                        sameCount++;
                        break;
                    }
                }
            }
            if (sameCount == count) {
                return clipContext;
            }
        }

        return null;    // 見つからなかった。
    }

    /**
     * 低精度マスク用に、被マスク描画オブジェクト群全体を囲む矩形（モデル座標系）を計算する。
     *
     * @param model              モデルのインスタンス
     * @param clippingContext    クリッピングマスクのコンテキスト
     * @param drawableObjectType 処理するオブジェクトタイプ
     */
    public void calcClippedTotalBounds(
        CubismModel model,
        T_ClippingContext clippingContext,
        CubismRenderer.DrawableObjectType drawableObjectType
    ) {
        final List<Integer> clippedDrawableIndices = resolveClippedDrawableIndices(
            model,
            clippingContext,
            drawableObjectType
        );
        applyClippedDrawableBounds(model, clippingContext, clippedDrawableIndices);
    }

    /**
     * Calculates the rectangle (in model coordinates) enclosing all mask Drawables and overwrites allClippedDrawRect.
     * Since HighPrecisionMask does not split the mask buffer, basing the rectangle on the mask Drawables
     * reduces flickering at the mask edges. The caller is responsible for setting isUsing.
     *
     * @param model           the model instance
     * @param clippingContext the clipping context
     * @return true if the rectangle was overwritten, false if the mask Drawables have no valid vertices
     */
    public boolean calcMaskDrawableTotalBounds(CubismModel model, T_ClippingContext clippingContext) {
        if (!accumulateDrawableIndicesBounds(
            model,
            clippingContext.clippingIdList,
            clippingContext.clippingIdCount,
            tmpTotalBounds
        )) {
            return false;
        }
        applyBoundsToRect(clippingContext.allClippedDrawRect, tmpTotalBounds);
        return true;
    }

    /**
     * Calculates the min/max of the rectangle (in model coordinates) enclosing the vertices of one Drawable.
     *
     * @param drawableVertices    the vertex array
     * @param drawableVertexCount the number of vertices
     * @param outBounds           the destination of the result {minX, minY, maxX, maxY}
     * @return true if there is at least one valid vertex, false otherwise
     */
    public boolean calcDrawableVerticesBounds(float[] drawableVertices, int drawableVertexCount, float[] outBounds) {
        resetBounds(outBounds);
        final int loop = drawableVertexCount * VERTEX_STEP;
        for (int pi = VERTEX_OFFSET; pi < loop; pi += VERTEX_STEP) {
            final float x = drawableVertices[pi];
            final float y = drawableVertices[pi + 1];
            if (x < outBounds[0]) {
                outBounds[0] = x;
            }
            if (y < outBounds[1]) {
                outBounds[1] = y;
            }
            if (x > outBounds[2]) {
                outBounds[2] = x;
            }
            if (y > outBounds[3]) {
                outBounds[3] = y;
            }
        }
        return outBounds[0] != Float.MAX_VALUE;
    }

    /**
     * Resolves the indices of the masked Drawables.
     * For OFFSCREEN, the child Drawables are collected into an internal reusable list,
     * so the returned list is overwritten on the next call.
     *
     * @param model              the model instance
     * @param clippingContext    the clipping context
     * @param drawableObjectType the type of the objects to process
     * @return the indices of the masked Drawables
     */
    public List<Integer> resolveClippedDrawableIndices(
        CubismModel model,
        T_ClippingContext clippingContext,
        CubismRenderer.DrawableObjectType drawableObjectType
    ) {
        switch (drawableObjectType) {
            case DRAWABLE:
            default:
                return clippingContext.clippedDrawableIndexList;
            case OFFSCREEN: {
                clippedOffscreenChildDrawableIndexList.clear();
                final int clippedOffscreenCount = clippingContext.clippedOffscreenIndexList.size();
                for (int i = 0; i < clippedOffscreenCount; i++) {
                    final int offscreenIndex = clippingContext.clippedOffscreenIndexList.get(i);
                    collectOffscreenChildDrawableIndexList(model, offscreenIndex, clippedOffscreenChildDrawableIndexList);
                }
                return clippedOffscreenChildDrawableIndexList;
            }
        }
    }

    /**
     * Calculates the min/max of the rectangle (in model coordinates) enclosing all the given Drawables.
     * Used for the masked Drawables (List).
     *
     * @param model           the model instance
     * @param drawableIndices the list of indices of the target Drawables
     * @param outBounds       the destination of the result {minX, minY, maxX, maxY}
     * @return true if there is at least one valid vertex, false otherwise
     */
    public boolean accumulateDrawableIndicesBounds(
        CubismModel model,
        List<Integer> drawableIndices,
        float[] outBounds
    ) {
        resetBounds(outBounds);
        for (int i = 0; i < drawableIndices.size(); i++) {
            mergeDrawableBounds(model, drawableIndices.get(i), outBounds);
        }
        return outBounds[0] != Float.MAX_VALUE;
    }

    /**
     * Calculates the min/max of the rectangle (in model coordinates) enclosing all the given Drawables.
     * Used for the mask Drawables (clippingIdList).
     *
     * @param model           the model instance
     * @param drawableIndices the array of indices of the target Drawables
     * @param drawableCount   the number of indices
     * @param outBounds       the destination of the result {minX, minY, maxX, maxY}
     * @return true if there is at least one valid vertex, false otherwise
     */
    public boolean accumulateDrawableIndicesBounds(
        CubismModel model,
        int[] drawableIndices,
        int drawableCount,
        float[] outBounds
    ) {
        resetBounds(outBounds);
        for (int i = 0; i < drawableCount; i++) {
            mergeDrawableBounds(model, drawableIndices[i], outBounds);
        }
        return outBounds[0] != Float.MAX_VALUE;
    }

    /**
     * Determines whether any of the given Drawables has valid vertices.
     *
     * @param model           the model instance
     * @param drawableIndices the list of indices of the target Drawables
     * @return true if at least one Drawable has valid vertices, false otherwise
     */
    public boolean hasAnyValidDrawableVertices(CubismModel model, List<Integer> drawableIndices) {
        for (int i = 0; i < drawableIndices.size(); i++) {
            final int drawableIndex = drawableIndices.get(i);
            final float[] drawableVertices = model.getDrawableVertices(drawableIndex);
            final int drawableVertexCount = model.getDrawableVertexCount(drawableIndex);
            if (calcDrawableVerticesBounds(drawableVertices, drawableVertexCount, tmpDrawableBounds)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Sets the rectangle (in model coordinates) calculated from the min/max to rect.
     *
     * @param rect   the destination rectangle
     * @param bounds the bounds of the rectangle {minX, minY, maxX, maxY}
     */
    public void applyBoundsToRect(csmRectF rect, float[] bounds) {
        rect.setX(bounds[0]);
        rect.setY(bounds[1]);
        rect.setWidth(bounds[2] - bounds[0]);
        rect.setHeight(bounds[3] - bounds[1]);
    }

    /**
     * offscreenに紐づいているpartの子のdrawableを格納先に格納する。
     *
     * @param model                  モデルのインスタンス
     * @param offscreenIndex         オフスクリーンのインデックス
     * @param childDrawableIndexList 対象になったdrawableの格納先
     */
    public void collectOffscreenChildDrawableIndexList(
        CubismModel model,
        int offscreenIndex,
        List<Integer> childDrawableIndexList
    ) {
        // 親オブジェクトを取得
        final int ownerIndex = model.getOffscreenOwnerIndices()[offscreenIndex];
        collectPartChildDrawableIndexList(model, ownerIndex, childDrawableIndexList);
    }

    /**
     * partの子のdrawableを格納先に格納する。
     *
     * @param model                  モデルのインスタンス
     * @param partIndex              パーツのインデックス
     * @param childDrawableIndexList 対象になったdrawableの格納先
     */
    public void collectPartChildDrawableIndexList(
        CubismModel model,
        int partIndex,
        List<Integer> childDrawableIndexList
    ) {
        PartChildDrawObjects childDrawObjects = model.getPartsHierarchy().get(partIndex).childDrawObjects;
        for (int i = 0; i < childDrawObjects.drawableIndices.size(); i++) {
            childDrawableIndexList.add(childDrawObjects.drawableIndices.get(i));
        }
        for (int i = 0; i < childDrawObjects.offscreenIndices.size(); i++) {
            collectOffscreenChildDrawableIndexList(
                model,
                childDrawObjects.offscreenIndices.get(i),
                childDrawableIndexList
            );
        }
    }

    /**
     * 画面描画に使用するクリッピングマスクのリストを取得する。
     *
     * @return 画面描画に使用するクリッピングマスクのリスト
     */
    public List<T_ClippingContext> getClippingContextListForDraw() {
        return clippingContextListForDraw;
    }

    /**
     * オフスクリーン描画に使用するクリッピングマスクのリストを取得する。
     *
     * @return オフスクリーン描画に使用するクリッピングマスクのリスト
     */
    public List<T_ClippingContext> getClippingContextListForOffscreen() {
        return clippingContextListForOffscreen;
    }

    /**
     * オフスクリーンフレームのインスタンス
     */
    protected T_RenderTarget currentMaskBuffer;
    /**
     * マスクのクリアフラグの配列
     */
    protected boolean[] clearedMaskBufferFlags;

    /**
     * カラーチャンネル(RGBA)のフラグのリスト(0:R, 1:G, 2:B, 3:A)
     */
    protected final List<CubismRenderer.CubismTextureColor> channelColors = new ArrayList<>();
    /**
     * マスク用クリッピングコンテキストのリスト
     */
    protected final List<T_ClippingContext> clippingContextListForMask = new ArrayList<>();
    /**
     * 描画用クリッピングコンテキストのリスト
     */
    protected final List<T_ClippingContext> clippingContextListForDraw = new ArrayList<>();

    /**
     * Offscreen用クリッピングコンテキストのリスト
     */
    protected final List<T_ClippingContext> clippingContextListForOffscreen = new ArrayList<>();

    /**
     * クリッピングマスクのバッファサイズ（初期値：256）
     */
    protected final CubismVector2 clippingMaskBufferSize = new CubismVector2(256, 256);
    /**
     * 生成するレンダーテクスチャの枚数
     */
    protected int renderTextureCount;

    /**
     * 一時計算用行列
     */
    protected CubismMatrix44 tmpMatrix = CubismMatrix44.create();
    /**
     * マスク計算のための一時計算用行列
     */
    protected CubismMatrix44 tmpMatrixForMask = CubismMatrix44.create();
    /**
     * 描画用の一時計算用行列
     */
    protected CubismMatrix44 tmpMatrixForDraw = CubismMatrix44.create();
    /**
     * マスク配置計算用の一時計算用矩形
     */
    protected csmRectF tmpBoundsOnModel = csmRectF.create();

    /**
     * マスクされるオフスクリーン描画オブジェクトのインデックスリスト。
     * 最適化のためにフィールドとして定義し、使用時にclearして使い回す。
     */
    protected final List<Integer> clippedOffscreenChildDrawableIndexList = new ArrayList<>();

    /**
     * Reusable CubismMatrix44 instance for rendering.
     * Optimization to avoid memory allocation per frame.
     */
    protected final CubismMatrix44 reusableMatrix = CubismMatrix44.create();

    /**
     * Resets the min/max to their initial values before calculation.
     *
     * @param bounds the rectangle to reset {minX, minY, maxX, maxY}
     */
    private static void resetBounds(float[] bounds) {
        bounds[0] = Float.MAX_VALUE;
        bounds[1] = Float.MAX_VALUE;
        bounds[2] = -Float.MAX_VALUE;
        bounds[3] = -Float.MAX_VALUE;
    }

    /**
     * Sets the rectangle enclosing the masked Drawables to allClippedDrawRect and determines isUsing.
     * If there are no valid vertices, sets isUsing to false and resets the rectangle to zero.
     *
     * @param model                  the model instance
     * @param clippingContext        the clipping context
     * @param clippedDrawableIndices the list of indices of the masked Drawables
     */
    private void applyClippedDrawableBounds(
        CubismModel model,
        T_ClippingContext clippingContext,
        List<Integer> clippedDrawableIndices
    ) {
        final csmRectF rect = clippingContext.allClippedDrawRect;
        if (accumulateDrawableIndicesBounds(model, clippedDrawableIndices, tmpTotalBounds)) {
            clippingContext.isUsing = true;
            applyBoundsToRect(rect, tmpTotalBounds);
        } else {
            clippingContext.isUsing = false;
            rect.setX(0.0f);
            rect.setY(0.0f);
            rect.setWidth(0.0f);
            rect.setHeight(0.0f);
        }
    }

    /**
     * Returns the index of the first clipping context in use, searching from the specified index.
     * Used by setupLayoutBounds() to assign layouts only to the clipping contexts in use.
     *
     * @param clipIndex the index to start searching from
     * @return the index of the clipping context in use
     */
    private int findUsingClipIndex(int clipIndex) {
        final int listSize = clippingContextListForMask.size();
        while (clipIndex < listSize && !clippingContextListForMask.get(clipIndex).isUsing) {
            clipIndex++;
        }

        // usingClipCount is the number of contexts whose isUsing is true,
        // and setupLayoutBounds() calls this method only that many times, so a context in use is always found.
        assert clipIndex < listSize;

        return clipIndex;
    }

    /**
     * Calculates the rectangle enclosing the vertices of one Drawable and merges it into the total rectangle.
     * Drawables without valid vertices are ignored.
     *
     * @param model         the model instance
     * @param drawableIndex the index of the target Drawable
     * @param totalBounds   the rectangle to merge into {minX, minY, maxX, maxY}
     */
    private void mergeDrawableBounds(CubismModel model, int drawableIndex, float[] totalBounds) {
        final float[] drawableVertices = model.getDrawableVertices(drawableIndex);
        final int drawableVertexCount = model.getDrawableVertexCount(drawableIndex);
        if (!calcDrawableVerticesBounds(drawableVertices, drawableVertexCount, tmpDrawableBounds)) {
            return; // Skip because no valid vertex was found.
        }
        if (tmpDrawableBounds[0] < totalBounds[0]) {
            totalBounds[0] = tmpDrawableBounds[0];
        }
        if (tmpDrawableBounds[1] < totalBounds[1]) {
            totalBounds[1] = tmpDrawableBounds[1];
        }
        if (tmpDrawableBounds[2] > totalBounds[2]) {
            totalBounds[2] = tmpDrawableBounds[2];
        }
        if (tmpDrawableBounds[3] > totalBounds[3]) {
            totalBounds[3] = tmpDrawableBounds[3];
        }
    }

    /**
     * Temporary array for rectangle calculation {minX, minY, maxX, maxY} (for all Drawables)
     */
    private final float[] tmpTotalBounds = new float[4];

    /**
     * Temporary array for rectangle calculation {minX, minY, maxX, maxY} (for a single Drawable)
     */
    private final float[] tmpDrawableBounds = new float[4];
}
