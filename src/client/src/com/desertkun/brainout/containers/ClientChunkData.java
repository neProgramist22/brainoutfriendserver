package com.desertkun.brainout.containers;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.SpriteCache;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.desertkun.brainout.data.FreePlayMap;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.Constants;
import com.desertkun.brainout.data.Map;
import com.desertkun.brainout.data.block.BlockData;
import com.desertkun.brainout.data.containers.ChunkData;
import com.desertkun.brainout.data.containers.BlockMatrixData;
import com.desertkun.brainout.data.interfaces.RenderContext;

public class ClientChunkData extends ChunkData
{
    private boolean visible;

    // Round world vertices before adding the integer camera displacement. Adjacent
    // chunks share the same grid. For 16 texels across a quarter-pixel grid,
    // a 1/128 pixel bias keeps nearest sampling between boundary cases.
    private static final String TILE_VERTEX =
        "attribute vec4 a_position; attribute vec4 a_color; attribute vec2 a_texCoord0;" +
        "uniform mat4 u_projectionViewMatrix; uniform vec2 u_halfSize;" +
        "varying vec4 v_color; varying vec2 v_texCoords;" +
        "void main() {" +
        "  v_color = a_color; v_color.a *= 255.0/254.0; v_texCoords = a_texCoord0;" +
        "  mat4 m = u_projectionViewMatrix;" +
        "  gl_Position = m * a_position;" +
        "  if (m[0].y == 0.0 && m[1].x == 0.0) {" +
        "    vec2 world = a_position.xy * vec2(m[0].x, m[1].y) * u_halfSize;" +
        "    vec2 shift = floor(m[3].xy * u_halfSize + 0.5);" +
        "    gl_Position.xy = (floor(world * 4.0 + 0.5) * 0.25 + shift + 0.0078125) / u_halfSize;" +
        "  }" +
        "}";

    private static final String TILE_FRAGMENT =
        "#ifdef GL_ES\nprecision mediump float;\n#endif\n" +
        "varying vec4 v_color; varying vec2 v_texCoords; uniform sampler2D u_texture;" +
        "void main() { vec4 tex = texture2D(u_texture, v_texCoords);" +
        " if (v_color.r == 0.0 && v_color.g == 1.0 && abs(v_color.a - 0.5) < 0.01) tex.rgb = mix(tex.rgb, vec3(41.,27.,26.)/255.,0.65);" +
        " else tex *= v_color; gl_FragColor = tex; }";


    public class ClientBlocksLayer extends BlocksLayer
    {
        private SpriteCache cache;
        private int cacheId;
        private ShaderProgram tileShader;
        private boolean soil;

        public ClientBlocksLayer(int layer)
        {
            super(layer);

            this.cacheId = -1;
        }

        public void init(boolean updateCache)
        {
            if (getMap() instanceof FreePlayMap)
            {
                tileShader = new ShaderProgram(TILE_VERTEX, TILE_FRAGMENT);
                if (!tileShader.isCompiled())
                {
                    Gdx.app.error("Terrain", tileShader.getLog());
                    tileShader.dispose();
                    tileShader = null;
                }
            }
            // SpriteCache owns and disposes its constructor shader.
            cache = tileShader == null ? new SpriteCache(4096, true) : new SpriteCache(4096, tileShader, true)
            {
                @Override public void setColor(com.badlogic.gdx.graphics.Color color)
                {
                    if (soil) super.setColor(0f, 1f, 0f, 0.5f);
                    else super.setColor(color);
                }
            };

            if (updateCache)
            {
                updateCache(this.layer);
            }
        }

        public void updateCache(int layer)
        {
            if (cache == null)
                return;

            BlocksLayer l = layers.get(layer);

            if (l == null)
                return;

            Map map = getMap();
            if (map == null)
                return;

            cache.clear();
            cache.beginCache();

            BlockData.CURRENT_DIMENSION = map.getDimension();
            BlockData.CURRENT_LAYER = layer;

            for (int j = 0; j < Constants.Core.CHUNK_SIZE; j++)
            {
                for (int i = 0; i < Constants.Core.CHUNK_SIZE; i++)
                {
                    BlockData item = l.getNoCheck(i, j);

                    if (item != null)
                    {
                        BlockData.CURRENT_X = i + idX * Constants.Core.CHUNK_SIZE;
                        BlockData.CURRENT_Y = j + idY * Constants.Core.CHUNK_SIZE;

                        soil = "ground".equals(item.getCreator().getID());
                        item.cache(map, cache);
                        soil = false;
                    }
                }
            }

            cacheId = cache.endCache();
        }

        public void render(Batch batch, RenderContext context)
        {
            if (cacheId >= 0)
            {
                batch.end();

                cache.setProjectionMatrix(batch.getProjectionMatrix());
                cache.begin();
                if (tileShader != null)
                    tileShader.setUniformf("u_halfSize", context.width * .5f, context.height * .5f);
                Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
                Gdx.gl.glEnable(GL20.GL_BLEND);
                cache.draw(cacheId);
                cache.end();

                batch.begin();
            }

            activeBlockList.render(batch, context);
        }

        @Override
        public void dispose()
        {
            super.dispose();

            if (this.cache != null)
            {
                cache.dispose();
            }
        }
    }

    public ClientChunkData(BlockMatrixData matrixData, int idX, int idY)
    {
        super(matrixData, idX, idY);
    }

    @Override
    protected BlocksLayer newLayer(int layer)
    {
        return new ClientBlocksLayer(layer);
    }

    @Override
    public void init()
    {
        for (BlocksLayer layer : layers)
        {
            if (layer == null)
                continue;

            layer.init();
        }

        super.init();
    }

    @Override
    protected void updateCache(int layer)
    {
        if (Gdx.graphics == null)
        {
            return;
        }

        ClientBlocksLayer blocksLayer = ((ClientBlocksLayer) layers.get(layer));

        if (blocksLayer != null)
        {
            blocksLayer.updateCache(layer);
        }
    }

    @Override
    public void renderLayer(Batch batch, RenderContext context, int layer)
    {
        visible = isVisible(context);

        if (visible)
        {
            BlocksLayer layer_ = layers.get(layer);

            if (layer_ == null)
                return;

            ((ClientBlocksLayer) layer_).render(batch, context);
        }
    }

    private boolean isVisible(RenderContext context)
    {
        Vector3 pos = context.camera.position;

        float
              watcherW = (BrainOutClient.getWidth() / Constants.Graphics.RES_SIZE),
              watcherH = (BrainOutClient.getHeight() / Constants.Graphics.RES_SIZE),
              watcherX = pos.x - watcherW / 2f,
              watcherY = pos.y - watcherH / 2f;

        float posX = idX * Constants.Core.CHUNK_SIZE,
              posY = idY * Constants.Core.CHUNK_SIZE;

        return
            watcherX < posX + Constants.Core.CHUNK_SIZE + Constants.Graphics.DISPLAY_ADDITINAL_BLOCKS &&
            watcherY < posY + Constants.Core.CHUNK_SIZE + Constants.Graphics.DISPLAY_ADDITINAL_BLOCKS &&
            watcherX + watcherW + Constants.Graphics.DISPLAY_ADDITINAL_BLOCKS > posX &&
            watcherY + watcherH + Constants.Graphics.DISPLAY_ADDITINAL_BLOCKS > posY;
    }

    @Override
    public void dispose()
    {
        super.dispose();
    }

    @Override
    public boolean hasUpdate()
    {
        return true;
    }

    public boolean isVisible()
    {
        return visible;
    }
}
