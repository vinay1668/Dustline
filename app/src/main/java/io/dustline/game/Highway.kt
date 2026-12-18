package io.dustline.game

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** Static Blender meshes, streamed landscape geometry and a transparent effect pass. */
class Highway(private val state:Session,private val res:Resources):GLSurfaceView.Renderer {
    private val vs=projection+"""
        attribute vec3 xyz,tint;
        uniform float offset;
        varying mediump vec3 col;
        varying highp vec3 world;
        void main(){
            world=xyz;world.z+=offset;col=tint;
            if(tint.b>3.5 && tint.g<.5){
                // Only foliage uses the original ground-level transition.
                world.y-=22.*smoothstep(61.,90.,world.z);
            }
            gl_Position=project(world);
            if(xyz.z < -500.) gl_Position=vec4(xyz.xy,.9999,1.);
        }
    """
    private val fs="""
        precision highp float;
        varying mediump vec3 col;
        varying highp vec3 world;
        uniform vec3 mist, sand;
        uniform sampler2D vista, road, stone, panoramas, noiseMap, wild;
        uniform float travel, biome;
        uniform vec4 camera;
        void main(){
            vec3 c=col;
            float opacity=1.;
            if(world.z < -500.){
                vec2 uv=vec2(.5+world.x*.401+camera.x*.009,(1.-world.y)*1.891);
                if(biome<.5)c=texture2D(vista,uv).rgb;
                else {
                    float cell=biome-1.;
                    vec2 start=vec2(mod(cell,3.),floor(cell/3.));
                    vec2 safeUV=clamp(uv,vec2(.018),vec2(.982));
                    c=texture2D(panoramas,(start+safeUV)/3.).rgb;
                }
                c=mix(c,mist,smoothstep(.844,.984,uv.y));
            } else {
                float x=abs(world.x),z=world.z+travel;
                if(c.b>3.5){
                    // Premultiplied atlas. Keep depth writes so overlapping branches occlude one another.
                    vec4 cut=texture2D(wild,col.rg);
                    if(cut.a<.41)discard;
                    c=cut.rgb/cut.a*(col.b-4.);
                    bool leaf=col.g<.5;
                    // Keep rock vertices fixed. Blend into the actual horizon before
                    // reaching the nearest edge of a newly streamed section.
                    if(!leaf){
                        opacity=1.-smoothstep(47.,91.,world.z);
                        if(opacity<=0.)discard;
                    }
                    if(leaf && biome==6.){
                        float gold=dot(c,vec3(.35,.57,.08));
                        c=mix(c,vec3(1.58,.78,.18)*gold,smoothstep(.0,.12,c.g-c.b));
                    }
                    if(leaf && biome==3.)c*=vec3(.68,.94,.85);
                    if(leaf && biome==0.)c*=vec3(1.32,.99,.81);
                    if(biome==7.)c*=vec3(.48,.57,.78);
                    if(biome==5. && !leaf)c=mix(c,vec3(dot(c,vec3(.5,.35,.15))),.59);
                    c*=.65+.35*smoothstep(.0,leaf?.92:1.52,world.y);
                    if(!leaf)c=mix(c,mist,.054+.066*smoothstep(1.,14.,world.y));
                    if(leaf && biome==1. && world.y<.6)c=mix(c,vec3(.75,.81,.88),.55);
                } else if(c.b>2.5){
                    // Graphic architecture, projected in world units so facade details scroll with the road.
                    vec2 pos=vec2((world.x+z)*1.07,world.y*.76);
                    vec2 cell=fract(pos);
                    vec2 building=floor(pos);
                    float seed=fract(sin(dot(building,vec2(.374,4.23)))*176.4);
                    float lit=step(.72,seed);
                    float litWindow=step(.14,cell.x)*step(.16,cell.y)*step(cell.y,.81);
                    float scar=texture2D(noiseMap,pos*.072).r;
                    vec3 wall=vec3(.19,.22,.29)*(.51+scar*.69);
                    vec3 glow=biome==9.?vec3(1.,.37,.063):mix(vec3(.45,.69,1.),vec3(1.,.78,.44),step(.84,seed));
                    if(biome==9.)wall*=vec3(1.11,.77,.59);
                    c=mix(wall,mix(wall*.39,glow*.89,lit),litWindow);
                    c*=.81+.14*cos(pos.x*4.)+.13*scar;
                    c*=.51+.49*smoothstep(0.,4.,world.y);
                } else if(c.r>1.5){
                    if(x<5.5){
                        vec3 tar=texture2D(road,vec2(world.x/11.+.5,z/24.)).rgb;
                        float smear=clamp(1.-abs(world.x-1.4-world.z*.082)*.29,0.,1.);smear*=smear;
                        float reflectance=smoothstep(.06,.55,tar.g)*smear*(.28+.72*smoothstep(-2.,25.,world.z));
                        c=tar*vec3(.83,.85,.95)+reflectance*vec3(.57,.28,.115);
                        c*=1.-.41*smoothstep(4.82,5.51,x);
                        if(biome==1.) c+=vec3(.17,.21,.24)*smoothstep(2.9,5.32,x);
                        if(biome==2. || biome==7.){
                            c*=vec3(.46,.52,.82);
                            c+=vec3(.12,.17,.31)*reflectance;
                            c+=vec3(.14,.28,.51)*smoothstep(4.48,5.1,x)*abs(sin(z*.44));
                        }
                        if(biome==1. || biome==5.)c*=vec3(.86,1.,1.19);
                        if(biome==4. || biome==9.)c*=vec3(1.11,.76,.7);
                        if(biome==3. || biome==6. || biome==1.){
                            float light=texture2D(noiseMap,vec2(world.x,z)*.074).r;
                            c*=1.-.47*smoothstep(1.7,5.3,x)*(1.-smoothstep(.2,.72,light));
                        }
                    } else {
                        vec2 ground=vec2(world.x,z);
                        c=texture2D(stone,ground*.159).rgb*sand;
                        c=mix(c,vec3(.49,.26,.15),.32*(1.-smoothstep(5.5,8.,x)));
                        c*=.64+.36*smoothstep(5.5,6.7,x);
                        vec3 soil=texture2D(noiseMap,ground*.125).rgb;
                        c*=.73+.51*soil.b;
                        if(biome==0. || biome==1. || biome==7. || biome==3. || biome==6.){
                            vec2 root=vec2((x-9.1)*.38,(mod(z+4.5,9.)-4.5)*.31);
                            c*=.49+.51*smoothstep(.13,1.2,length(root)+soil.r*.21);
                        }
                        if(biome==3. || biome==6. || biome==1.){
                            float shadow=smoothstep(.14,.72,texture2D(noiseMap,vec2(world.x,z)*.068).r);
                            c*=.39+.61*shadow;
                        }
                        if(biome==5. && world.x<0.)c=vec3(.06,.46,.59)+c*.21;
                        if(biome==2. || biome==8. || biome==9.) c*=.7;
                    }
                }
                c+=vec3(.054,.031,.012)*smoothstep(2.,34.,world.z);
                float fog=smoothstep(33.,110.,world.z);
                if(col.b>3.5)fog*=1.-.64*smoothstep(1.,7.,world.y);
                c=mix(c,mist,fog);
            }
            gl_FragColor=vec4(c,opacity);
        }
    """
    private val buffer=ByteBuffer.allocateDirect(6*4*162000).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var program=0
    private var aspect=.45f
    private var cam=0
    private var travel=0
    private var mist=0
    private var sand=0
    private var biome=0
    private var ax=0f
    private var az=0f
    private var co=1f
    private var si=0f
    private var cr=0f
    private var cg=0f
    private var cb=0f
    private val steel=0x344357
    private val black=0x121928
    private val gold=0xffb10a
    private val white=0xfff6d7
    private val cyan=0x3dfffa
    private val red=0xff3920
    private val view=FloatArray(4)
    private lateinit var fleet:Fleet
    private lateinit var fx:Effects
    private var frameStart=0L
    private var offset=0
    private val terrain=IntArray(1)
    private val pieces=IntArray(25)
    private var cachedRegion=-1
    private var frames=0
    private var lastFrame=0L
    private val textures=IntArray(6)
    private fun texture(i:Int,resource:Int,name:String) {
        glActiveTexture(GL_TEXTURE0+i)
        glBindTexture(GL_TEXTURE_2D,textures[i])
        val input=BitmapFactory.decodeResource(res,resource)
        // Power-of-two dimensions allow a full mip chain on ES 2.0.
        val bmp=if(i==5) Bitmap.createScaledBitmap(input,1024,1024,true) else input
        if(input!==bmp)input.recycle()
        GLUtils.texImage2D(GL_TEXTURE_2D,0,bmp,0)
        bmp.recycle()
        val wrap=if(i==0 || i==3 || i==5)GL_CLAMP_TO_EDGE else GL_REPEAT
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,wrap)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,wrap)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        if(i!=0 && i!=3)glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,if(i!=0 && i!=3)GL_LINEAR_MIPMAP_LINEAR else GL_LINEAR)
        glUniform1i(glGetUniformLocation(program,name),i)
    }
    override fun onSurfaceCreated(gl:GL10?,cfg:EGLConfig?){
        program=compileProgram(vs,fs,"xyz","tint")
        offset=glGetUniformLocation(program,"offset")
        glGenBuffers(1,terrain,0)
        cachedRegion=-1
        glUseProgram(program); glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL)
        cam=glGetUniformLocation(program,"camera"); travel=glGetUniformLocation(program,"travel")
        biome=glGetUniformLocation(program,"biome")
        mist=glGetUniformLocation(program,"mist"); sand=glGetUniformLocation(program,"sand")
        glEnableVertexAttribArray(0); glEnableVertexAttribArray(1)
        glGenTextures(textures.size,textures,0)
        texture(0,R.drawable.horizon,"vista")
        texture(1,R.drawable.macadam,"road")
        texture(2,R.drawable.sandstone,"stone")
        texture(3,R.drawable.theaters,"panoramas")
        texture(4,R.drawable.turbulence,"noiseMap")
        texture(5,R.drawable.wilderness,"wild")
        fleet=Fleet(res)
        fx=Effects()
    }
    override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){ glViewport(0,0,w,h); aspect=w.toFloat()/h }
    override fun onDrawFrame(gl:GL10?){
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        synchronized(state){
            val r=state.run ?: return
            val shake=if(state.motion) r.shake*.064f else 0f
            view[0]=r.x*.425f;view[1]=aspect
            view[2]=sin(r.elapsed*164)*shake;view[3]=cos(r.elapsed*142)*shake
            glUseProgram(program)
            glUniform4fv(cam,1,view,0)
            glUniform1f(travel,r.distance);glUniform1f(biome,r.region.toFloat())
            when(r.region){
                0->{ uniform(mist,0xe49058); glUniform3f(sand,1.04f,1.08f,1.08f) }
                1->{ uniform(mist,0xbdeaff); glUniform3f(sand,1.36f,2.41f,3.2f) }
                2->{uniform(mist,0x383957);glUniform3f(sand,.43f,.68f,1.27f)}
                3->{uniform(mist,0x91b798);glUniform3f(sand,.39f,1.10f,.63f)}
                4->{uniform(mist,0xad673f);glUniform3f(sand,.82f,.78f,.63f)}
                5->{uniform(mist,0xb6d9d9);glUniform3f(sand,1.24f,1.77f,1.78f)}
                6->{uniform(mist,0xe9b47a);glUniform3f(sand,.95f,1.07f,.58f)}
                7->{uniform(mist,0x435475);glUniform3f(sand,.49f,.88f,1.59f)}
                8->{uniform(mist,0xaf7783);glUniform3f(sand,.97f,1.38f,2.06f)}
                else->{uniform(mist,0x99473c);glUniform3f(sand,.86f,.69f,.75f)}
            }
            if(r.region!=cachedRegion)cacheTerrain(r)
            glUniform1f(offset,0f)
            buffer.clear(); origin(0f,0f)
            color(0); face(-1f,.42f,-999f,1f,.42f,-999f,1f,1f,-999f,-1f,1f,-999f)
            cr=2f; flat(0f,0f,52f,150f,121f)
            if(r.warning>0 && !r.done){
                origin(r.strikeX,0f)
                val alarm=if((r.warning*10).toInt()%2==0)0xff3520 else 0xff9a29
                color(0x842b30);flat(0f,.032f,2.8f,2.72f,12f)
                color(alarm)
                for(k in -1..1 step 2)flat(k*1.35f,.044f,2.8f,.075f,12f)
                for(j in 0..7)flat(0f,.046f,j*1.5f-2.6f,2.69f,.1f)
            }
            for(e in r.targets){
                origin(e.x,e.z)
                val t=e.type
                if(t.crate) crate(t,e.flash>0)
                else if(t==UnitType.MINE) mine()
                else if(t==UnitType.DRONE) rotors(e)
                else if(t==UnitType.INTEL){
                    box(0f,.54f,0f,1.47f,.93f,1.1f,black,.87f)
                    box(0f,.96f,0f,1.49f,.21f,1.14f,gold)
                    for(k in -1..1 step 2)box(k*.49f,.61f,0f,.17f,.98f,1.15f,gold)
                    box(0f,1.17f,0f,.44f,.16f,.18f,steel)
                    box(0f,.58f,-.59f,.47f,.24f,.09f,white)
                }
                if(r.mission.primary(t) && r.count<r.goal){
                    val h=if(t==UnitType.INTEL)2.17f else if(t==UnitType.DRONE)2.87f else 3.91f
                    color(gold)
                    v(-.54f,h,0f);v(.54f,h,0f);v(0f,h-.48f,0f)
                }
                if(e.hp<e.life && !t.crate && t!=UnitType.BOSS && t!=UnitType.MINE) {
                    val f=e.hp/e.life
                    box(0f,3.05f,0f,1.95f,.16f,.12f,black)
                    box(f-.93f,3.08f,-.07f,1.86f*f,.115f,.12f,0xff492e)
                }
            }
            val count=buffer.position()/6
            buffer.position(0); glVertexAttribPointer(0,3,GL_FLOAT,false,24,buffer)
            buffer.position(3); glVertexAttribPointer(1,3,GL_FLOAT,false,24,buffer)
            glDrawArrays(GL_TRIANGLES,0,count)
            drawTerrain(r.distance)
            fleet.draw(r,view)
            fx.draw(r,view,state.motion)
        }
        val now=System.nanoTime()
        if(now-lastFrame>500000000L){frameStart=now;frames=0}
        lastFrame=now
        if(++frames==121){
            val fps=120000000000.0/(now-frameStart)
            Log.i("Dustline","120 intervals at native size: $fps fps, GL error ${glGetError()}")
            frames=1;frameStart=now
        }
    }
    private fun uniform(loc:Int,c:Int){color(c); glUniform3f(loc,cr,cg,cb)}
    private fun origin(x:Float,z:Float,a:Float=0f){ax=x; az=z; co=cos(a); si=sin(a)}
    private fun color(c:Int,s:Float=1f){
        cr=(c shr 16 and 255)*s/255; cg=(c shr 8 and 255)*s/255; cb=(c and 255)*s/255
    }
    private fun v(x:Float,y:Float,z:Float){
        buffer.put(ax+co*x+si*z).put(y).put(az+co*z-si*x).put(cr).put(cg).put(cb)
    }
    private fun face(a:Float,b:Float,c:Float,d:Float,e:Float,f:Float,g:Float,h:Float,i:Float,j:Float,k:Float,l:Float){
        v(a,b,c);v(d,e,f);v(g,h,i);v(a,b,c);v(g,h,i);v(j,k,l)
    }
    private fun flat(x:Float,y:Float,z:Float,w:Float,d:Float){
        val l=x-w/2;val r=x+w/2;val a=z-d/2;val b=z+d/2
        face(l,y,a,r,y,a,r,y,b,l,y,b)
    }
    private fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,c:Int,taper:Float=1f){
        val l=x-w/2; val r=x+w/2; val a=z-d/2; val b=z+d/2; val u=y+h/2; val o=y-h/2
        val L=x-w*taper/2; val R=x+w*taper/2; val A=z-d*taper/2; val B=z+d*taper/2
        color(c,1.09f); flat(x,u,z,w*taper,d*taper)
        color(c,.74f); face(l,o,a,r,o,a,R,u,A,L,u,A)
        color(c,.57f); face(l,o,b,l,o,a,L,u,A,L,u,B)
        color(c,.92f); face(r,o,a,r,o,b,R,u,B,R,u,A)
        color(c,.66f); face(l,o,b,r,o,b,R,u,B,L,u,B)
    }
    private fun rotors(e:Target){
        for(k in -1..1 step 2)for(j in -1..1 step 2){
            origin(e.x+k*.885f,e.z+j*.56f,e.age*35*k)
            box(0f,1.78f,0f,.1f,.06f,.94f,black)
            box(0f,1.78f,0f,.94f,.06f,.1f,black)
        }
        origin(e.x,e.z)
    }
    private fun mine(){
        box(0f,.27f,0f,1.44f,.51f,1.44f,black,.78f)
        box(0f,.52f,0f,1f,.14f,1f,red)
        box(0f,.62f,0f,.48f,.12f,.48f,0xffda47)
        for(j in -1..1 step 2) box(j*.52f,.39f,0f,.15f,.14f,1.33f,gold)
    }
    private fun crate(t:UnitType,flash:Boolean){
        val c=when(t){UnitType.GUN->0x00bff7;UnitType.ROCKET->0xbd62fe;else->0x22dc82}
        color(black);flat(0f,.04f,0f,1.94f,1.87f)
        box(0f,.86f,0f,1.7f,1.67f,1.67f,if(flash) white else c)
        box(0f,.91f,-.84f,1.4f,1.38f,.08f,0x133054)
        for(k in -1..1 step 2){
            box(k*.79f,.88f,0f,.17f,1.79f,1.83f,steel)
            box(0f,.88f+k*.76f,-.93f,1.75f,.14f,.08f,c)
        }
        box(0f,1.735f,0f,.98f,.07f,1.69f,c)
        when(t){
            UnitType.REPAIR->{box(0f,.92f,-.94f,.32f,1.03f,.08f,white);box(0f,.92f,-.94f,1.03f,.32f,.08f,white)}
            UnitType.GUN->for(j in -1..1) {
                box(j*.335f,.88f,-.94f,.21f,.62f,.09f,white)
                box(j*.335f,1.26f,-.94f,.21f,.23f,.09f,white,.35f)
                box(j*.335f,.47f,-.94f,.22f,.09f,.09f,gold)
            }
            else->{
                box(0f,.97f,-.94f,.47f,.95f,.12f,white,.48f)
                box(0f,.68f,-.94f,.9f,.32f,.11f,white,.42f)
                box(0f,.39f,-.94f,.26f,.21f,.11f,gold)
            }
        }
    }
    // Bend the photographed surfaces in depth to give slopes and tree crowns
    // parallax. Every patch shares the same static terrain VBO as the road furniture.
    private fun patch(tile:Int,w:Float,h:Float,seed:Float,base:Float,depth:Float,shade:Float) {
        val rock=tile>=2
        val mirror=sin(seed*13.7f)<0f
        val cols=if(rock)8 else 4
        val rows=if(rock)4 else 3
        val u0=if(tile%2==0).002f else .503f
        val v0=if(rock).53f else .003f
        fun point(i:Int,j:Int) {
            val u=i.toFloat()/cols
            val v=j.toFloat()/rows
            val t=u*2-1
            val ridge=if(rock) .13f*sin(seed+u*17f+v*2f) else 0f
            val bulge=(1-t*t)*sin(v*2.56f+.23f)
            val y=base+h*v*(1f+if(rock).099f*sin(9f*u+seed) else .033f*t)
            cr=u0+(if(mirror)1-u else u)*.495f
            cg=v0+(1-v)*if(rock).463f else .493f
            cb=4f+shade*(1f+.069f*t+.19f*ridge)
            this@Highway.v(t*w*.5f,y,depth*(ridge-bulge))
        }
        for(i in 0 until cols)for(j in 0 until rows){
            point(i,j);point(i+1,j);point(i+1,j+1)
            point(i,j);point(i+1,j+1);point(i,j+1)
        }
    }
    private fun outcrop(seed:Float,h:Float,w:Float,alpine:Boolean){
        val tile=if(alpine)3 else 2
        patch(tile,w,h,seed,-.075f*h,w*.16f,.93f+.092f*cos(seed))
    }
    private fun tree(height:Float,seed:Float,pine:Boolean=false){
        val w=height*(if(pine).64f else .91f+.15f*sin(seed*7f))
        patch(if(pine)1 else 0,w,height,seed,-height*.044f,w*.19f,.96f+.12f*cos(seed*5.3f))
    }
    // Twenty-four road sections form a circular VBO. Only the visible slice is
    // submitted. A single depth translation scrolls all of its geometry.
    private fun cacheTerrain(r:Run){
        buffer.clear()
        for(i in 0 until 24){
            pieces[i]=buffer.position()/6
            section(r,i)
        }
        pieces[24]=buffer.position()/6
        glBindBuffer(GL_ARRAY_BUFFER,terrain[0])
        buffer.position(0)
        glBufferData(GL_ARRAY_BUFFER,pieces[24]*24,buffer,GL_STATIC_DRAW)
        glBindBuffer(GL_ARRAY_BUFFER,0)
        cachedRegion=r.region
    }
    private fun drawTerrain(distance:Float){
        glBindBuffer(GL_ARRAY_BUFFER,terrain[0])
        glVertexAttribPointer(0,3,GL_FLOAT,false,24,0)
        glVertexAttribPointer(1,3,GL_FLOAT,false,24,12)
        val z=distance%216f
        val start=(z/9f).toInt()
        val end=start+13
        glEnable(GL_BLEND)
        glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA)
        glUniform1f(offset,-z)
        glDrawArrays(GL_TRIANGLES,pieces[start],pieces[min(24,end)]-pieces[start])
        if(end>24){
            glUniform1f(offset,216f-z)
            glDrawArrays(GL_TRIANGLES,0,pieces[end-24])
        }
        glDisable(GL_BLEND)
        glBindBuffer(GL_ARRAY_BUFFER,0)
    }
    private fun building(h:Float,ruins:Boolean){
        val body=if(ruins)0x493737 else 0x29354a
        cr=.5f;cg=0f;cb=3f
        face(-3.1f,0f,-3.4f,3.1f,0f,-3.4f,3.1f,h,-3.4f,-3.1f,h,-3.4f)
        for(k in -1..1 step 2){
            val a=k*3.1f
            face(a,0f,-3.4f,a,0f,3.4f,a,h,3.4f,a,h,-3.4f)
        }
        box(0f,h,0f,6.31f,.22f,6.94f,body)
        box(.57f,h+.41f,0f,3.2f,.87f,3.33f,steel)
        box(-.7f,h+1.6f,0f,.113f,3.3f,.13f,black)
        box(-.7f,h+3.31f,0f,.15f,.16f,.16f,red)
        for(i in -1..1)box(i*2.89f,h*.5f,-3.45f,.145f,h,.15f,body)
    }
    private fun sceneryProp(region:Int,k:Int,id:Int,z:Float,n:Float,m:Float){
        origin(k*(12.3f+3f*m),z)
        when(region){
            2,9->building(4.6f+13.8f*n,region==9)
            3,6->{
                for(j in 0..2){
                    val seed=id*2.65f+j*3.4f+k
                    origin(k*(8.97f+j*2.76f+n),z-2+j*3.1f,-k*(.28f+.24f*sin(seed)))
                    tree(3.38f+m*3.2f+j*1.31f+sin(seed),seed)
                    if(j==0){
                        origin(k*(6.96f+n),z+1.25f,-k*.41f)
                        tree(1.35f+n*.77f,seed+.5f)
                    }
                }
            }
            4->{
                val h=6+m*8
                box(0f,h*.5f,0f,1.64f,h,1.64f,0x634335,.59f)
                for(j in 0..2)box(0f,h-j*.88f,0f,1.06f,.39f,1.06f,if(j==0)0xff7620 else white)
                box(0f,1.56f,-2.4f,5.23f,3.12f,3.1f,0x816a56,.86f)
                box(0f,2.8f,-2.4f,4.71f,.33f,3.18f,0x482e2a)
            }
            5->if(k>0){outcrop(n,3+7*m,11.8f,false);origin(8.6f,z-2);tree(3+n*3,n)}
            8->{
                for(j in 0..(id%3)){
                    val y=1.14f+j*2.27f
                    box(0f,y,0f,6.31f,2.23f,5.17f,if((j+id)%2==0)0xa84831 else 0x34637a)
                    for(l in -3..3)box(l*.811f,y,-2.61f,.096f,2.22f,.13f,steel)
                }
            }
        }
    }
    private fun section(r:Run,id:Int){
        val snow=r.region==1; val night=r.region==2 || r.region==7 || r.region==9
        val wild=r.region==0 || snow || r.region==7
        for(k in -1..1 step 2){
                val z=id*9f
                val n=abs(sin(id*32.63f+k*13.5f))
                val m=abs(sin(id*7.213f-k*33.2f))
                if(wild && id%2==0){
                    val seed=id*1.2f+k
                    origin(k*(19.9f+n*7f),z+k*4.1f,-k*(.28f+.22f*n))
                    outcrop(seed,4.7f+m*m*10.43f,19.2f+n*6.1f,r.region!=0)
                    origin(k*(13.7f+m*3f),z+5.1f,-k*.53f)
                    outcrop(seed+3.9f,2.47f+n*4.4f,9.9f+m*5.9f,r.region!=0)
                }
                if(!wild)sceneryProp(r.region,k,id,z,n,m)
                origin(k*5.94f,z)
                for(j in 0..2){
                    box(0f,.38f,j*3f,.145f,.76f,.18f,0x594c4c)
                    box(-k*.035f,.78f,j*3f,.198f,.093f,.22f,if(night)cyan else 0xffbe4b)
                }
                box(0f,.58f,0f,.135f,.27f,9.008f,0x7c7271)
                box(0f,.714f,0f,.179f,.049f,9.008f,0xe7b888)
                box(0f,.46f,0f,.178f,.054f,9.008f,0xb99a77)
                color(0x332933);flat(-.114f,.018f,0f,.36f,9.03f)
                if((id+2*k+4)%4==0 && r.region!=5){
                    origin(k*7.23f,z)
                    box(0f,3.52f,0f,.219f,7.1f,.22f,0x443337,.68f)
                    for(j in 0..1){
                        box(0f,6.21f+j*.59f,0f,2.33f,.112f,.11f,0x493741)
                        for(side in -1..1 step 2)box(side*.95f,6.36f+j*.59f,0f,.13f,.25f,.12f,steel)
                    }
                    for(side in -1..1 step 2){
                        val a=side*.95f
                        color(0x33303d)
                        for(j in 0..11){
                            val y=7f-1.08f*sin(j*PI.toFloat()/12)
                            val v=7f-1.08f*sin((j+1)*PI.toFloat()/12)
                            face(a,y,j*3f,a+.029f,y+.04f,j*3f,a+.029f,v+.04f,j*3f+3,a,v,j*3f+3)
                        }
                    }
                }
                if(id%4==1){
                    origin(k*6.46f,z)
                    box(0f,1.18f,0f,.1f,2.36f,.11f,steel)
                    box(0f,2.047f,0f,1.16f,1.39f,.11f,black)
                    for(j in -1..1 step 2){
                        color(if(night)cyan else gold)
                        face(-k*.47f,2.05f,-.07f,-k*.04f,2.05f,-.07f,k*.48f,2.05f+j*.61f,-.07f,k*.05f,2.05f+j*.61f,-.07f)
                    }
                }
                if(!wild)continue
                val seed=id*7.872f+k
                origin(k*(9.21f+n*1.83f),z+m,-k*.46f)
                if(snow){
                    tree(4.27f+3.18f*n,seed,true)
                    origin(k*(12.79f+m),z+3.1f,-k*.3f)
                    tree(5.3f+4.8f*m,seed+2.1f,true)
                }else{
                    outcrop(seed,.84f+n*1.47f,3.3f+m*2.82f,r.region==7)
                    origin(k*(7.9f+n),z+m-1.64f,-k*.37f)
                    outcrop(seed+1.5f,.41f+.51f*m,1.37f+n*1.93f,r.region==7)
                }
                for(j in 0..2){
                    val q=sin(seed+2.77f*j)
                    origin(k*(7.11f+.85f*n+.62f*q),z-4.1f+j*2.61f+.55f*q,-k*.34f)
                    if(j==1 || q>.56f)outcrop(seed+j,.29f+.13f*q,.94f+.48f*q,r.region!=0)
                    else patch(0,1.13f+.43f*q,.91f+.29f*q,seed+j,-.38f,.13f,if(snow).88f else 1.05f)
                }
        }
    }
}
