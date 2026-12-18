package io.dustline.game

import android.opengl.GLES20.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** One transparent pass. Soft ground contacts, camera-facing hot cores, smoke and tracers. */
internal class Effects {
    private val id=compileProgram(projection+"""
        attribute vec3 point, uv;
        attribute vec4 color;
        varying mediump vec3 tc;
        varying lowp vec4 pigment;
        void main(){
            tc=uv;pigment=color;
            gl_Position=project(point);
        }
    ""","""
        precision mediump float;
        uniform sampler2D turbulence;
        varying vec3 tc;
        varying lowp vec4 pigment;
        void main(){
            float d=dot(tc.xy,tc.xy);
            float a=max(0.,1.-d);
            vec3 c=pigment.rgb;
            if(tc.z>3.5){
                float age=pigment.r;
                vec2 coord=tc.xy*.43+vec2(pigment.g,pigment.b+age*.32);
                vec3 n=texture2D(turbulence,coord).rgb;
                float swirl=texture2D(turbulence,coord*1.82+n.gb*.17-vec2(age*.1,age*.47)).g;
                float density=1.-d+(n.r-.53)*.92+(swirl-.5)*.59;
                a=smoothstep(.08,.57,density)*(1.-smoothstep(.66,1.,d));
                float fire=density*.67+n.b*.58+swirl*.47-1.33*age;
                vec3 smoke=mix(vec3(.047,.044,.058),vec3(.48,.441,.409),.24*n.r+.54*swirl+.22*tc.y);
                vec3 flame=mix(vec3(.56,.075,.016),vec3(1.,.46,.026),smoothstep(.41,.75,fire));
                flame=mix(flame,vec3(1.,.96,.62),smoothstep(.65,1.06,fire));
                c=mix(smoke,flame,smoothstep(.34,.62,fire));
            } else if(tc.z<.5){
                a=1.-smoothstep(.37,1.,d);
            } else if(tc.z<1.5){
                a=a*a;
                c+=vec3(1.,.79,.32)*(1.-smoothstep(.0,.29,d));
            } else if(tc.z<2.5){
                a=a*a*(.89+.11*sin(tc.x*9.+tc.y*7.));
            } else{
                a*=a;
                c+=vec3(.71,.73,.54)*(1.-smoothstep(.0,.24,d));
            }
            gl_FragColor=vec4(c,a*pigment.a);
        }
    ""","point","uv","color")
    private val cam=glGetUniformLocation(id,"camera")
    private val noise=glGetUniformLocation(id,"turbulence")
    private val data=ByteBuffer.allocateDirect(1024*6*40).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val corners=floatArrayOf(-1f,-1f,1f,-1f,1f,1f,-1f,-1f,1f,1f,-1f,1f)
    private fun sprite(x:Float,y:Float,z:Float,w:Float,h:Float,col:Int,opacity:Float,kind:Int=1,dx:Float=0f){
        if(data.remaining()<60)return
        val red=(col shr 16 and 255)/255f;val green=(col shr 8 and 255)/255f;val blue=(col and 255)/255f
        for(i in 0..10 step 2){
            val a=corners[i];val b=corners[i+1]
            val up=if(kind==0 || kind==3)0f else h*.87f
            val forward=if(up==0f)h else h*.52f
            data.put(x+a*w+b*dx).put(y+b*up).put(z+b*forward)
            data.put(a).put(b).put(kind.toFloat()).put(red).put(green).put(blue).put(opacity)
        }
    }
    fun draw(r:Run,view:FloatArray,motion:Boolean){
        data.clear()
        for(e in r.targets){
            val a=e.type.radius
            val shadow=if(e.type.crate)1.29f else if(e.type==UnitType.DRONE).89f else 1.84f
            sprite(e.x-.25f,.043f,e.z-.42f,shadow*a,shadow*a*1.35f,0x110d1b,.67f,0)
            if(e.type==UnitType.INTEL)sprite(e.x,.07f,e.z,1.67f,1.84f,0xffbb23,.93f,0)
            if(e.type==UnitType.SOLDIER && e.shot>5.87f)sprite(e.x,1.51f,e.z-1.16f,.47f,.42f,0xff9a12,1f)
            if(e.type.crate){
                val c=when(e.type){UnitType.GUN->0x21caff;UnitType.ROCKET->0xdb44ff;else->0x35fa7d}
                sprite(e.x,.09f,e.z,1.84f,1.83f,c,.67f,0)
            }
            if(e.type==UnitType.DRONE)sprite(e.x,1.58f,e.z-.75f,.45f,.29f,0xff2407,.72f)
            if(e.type==UnitType.MINE)sprite(e.x,.68f,e.z,.99f,.68f,0xff2204,.6f)
        }
        if(r.hull>0){
            sprite(r.x-.27f,.047f,-.47f,1.98f,2.96f,0x0c101f,.67f,0,r.lean*2.4f)
            sprite(r.x,.052f,-.04f,1.63f,2.58f,0x0a0c15,.82f,0,r.lean*2f)
            if(motion)for(k in -1..1 step 2)for(j in 0..10){
                val d=(r.distance+j*.395f)%4.27f
                val w=.21f+.18f*d
                val x=r.x+k*(1.05f+d*.11f)+sin(j*8.23f)*.14f-r.lean*(1.6f+d)
                sprite(x,.18f+d*.14f,-1.6f-d,w,w*.75f,0xffcb91,.34f-d*.075f,2)
            }
            for(k in -1..1 step 2){
                sprite(r.x+k*.754f-2.12f*r.lean,1.018f,-2.15f-k*.75f*r.lean,.63f,.24f,0xff1802,.91f)
            }
            if(r.fire>r.interval-.061f) for(i in 0 until r.guns){
                val x=r.x+(i-(r.guns-1)*.5f)*.47f+2.24f*r.lean
                val size=.84f-7f*(r.interval-r.fire)
                sprite(x,1.99f,2.38f,size,size,0xff7611,.94f)
                sprite(x,1.98f,2.68f,.17f,.89f,0xffd549,1f,3)
            }
        }
        for(b in r.bullets){
            val hostile=b.vz<0
            val color=if(hostile)0xff1b00 else if(b.guided)0x59ebff else if(r.overdrive>0)0xff5c13 else 0xffa31b
            val w=if(hostile).49f else if(b.guided).28f else .126f
            val y=if(hostile)1.1f else 1.94f
            sprite(b.x,y,b.z,w*1.68f,1.46f,color,.62f,3,b.vx/b.vz*1.46f)
            sprite(b.x,y,b.z,w*.72f,1.03f,color,1f,3,b.vx/b.vz)
            if(hostile){
                sprite(b.x,y,b.z,.83f,.72f,color,.92f)
                sprite(b.x,.06f,b.z,.89f,1.23f,color,.78f,0)
            }
            if(b.guided)for(j in 1..6)sprite(b.x-j*.49f*b.vx/b.vz,y,b.z-j*.49f,.14f+j*.043f,.29f,0xb5e4fb,.53f-j*.077f,2)
        }
        for(b in r.blasts){
            val f=b.age/1.36f
            val alpha=(1-f*f).coerceIn(0f,1f)
            val size=b.size
            sprite(b.x,.09f,b.z,size*2.26f,size*2.11f,0x181110,alpha*.76f,0)
            if(f<.32f)sprite(b.x,.12f,b.z,size*3.79f,size*3.7f,0xff7018,.75f-f*2.21f,0)
            // As the core cools the staggered plumes gain altitude and drift downwind.
            for(j in 0..4){
                val u=f-j*.023f
                if(u<0)continue
                val a=b.seed+j*2.407f
                val d=(.21f+sqrt(u)*.76f)*size
                val radius=size*(.38f+min(1f,u*5.9f)+u*.39f)*(1f-.063f*j)
                val heat=((u*1.49f+.047f*j).coerceAtMost(1f)*255).toInt()
                val values=(heat shl 16) or (((b.seed*34).toInt()+j*17 and 255) shl 8) or (j*49)
                sprite(b.x+cos(a)*d+u*.38f,.78f+size*(u*2.18f+.62f*abs(sin(a))),b.z+sin(a)*d,
                    radius,radius*1.1f,values,alpha*.91f,4)
            }
            if(f<.15f)sprite(b.x,1.14f,b.z-1.12f,size*2.8f,size*2.2f,0xff8113,.76f-f*4.92f)
        }
        for(p in r.sparks){
            val fade=min(1f,p.time*4)
            val smoke=p.color==0x393549
            val size=p.size*(if(smoke) 2.65f-p.time*2 else 1.26f)*sqrt(fade)
            if(smoke)sprite(p.x,p.y,p.z,size*.63f,size*.55f,0x241e27,fade*.61f,2)
            else {
                sprite(p.x,p.y,p.z,size*.37f,size*.32f,p.color,fade)
                sprite(p.x,p.y,p.z,.042f,p.size*.66f,0xffd679,.93f*fade,1,p.vx*.056f)
            }
        }
        glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);glDepthMask(false)
        glUseProgram(id);glUniform1i(noise,4);glUniform4fv(cam,1,view,0)
        val count=data.position()/10
        glEnableVertexAttribArray(2)
        data.position(0);glVertexAttribPointer(0,3,GL_FLOAT,false,40,data)
        data.position(3);glVertexAttribPointer(1,3,GL_FLOAT,false,40,data)
        data.position(6);glVertexAttribPointer(2,4,GL_FLOAT,false,40,data)
        glDrawArrays(GL_TRIANGLES,0,count)
        glDisableVertexAttribArray(2)
        glDisable(GL_BLEND);glDepthMask(true)
    }
}
