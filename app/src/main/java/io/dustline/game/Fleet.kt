package io.dustline.game

import android.content.res.Resources
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.util.Log
import kotlin.math.abs
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGL10

/** Prefer hardware edge coverage, falling back to a regular RGB surface on older drivers. */
val surfaceConfig = GLSurfaceView.EGLConfigChooser { egl, display ->
    val count = IntArray(1)
    val spec = intArrayOf(EGL10.EGL_RENDERABLE_TYPE,4,EGL10.EGL_SURFACE_TYPE,EGL10.EGL_WINDOW_BIT,
        EGL10.EGL_RED_SIZE,8,EGL10.EGL_GREEN_SIZE,8,EGL10.EGL_BLUE_SIZE,8,EGL10.EGL_DEPTH_SIZE,16,EGL10.EGL_NONE)
    check(egl.eglChooseConfig(display,spec,null,0,count) && count[0]>0)
    val choices=arrayOfNulls<javax.microedition.khronos.egl.EGLConfig>(count[0])
    egl.eglChooseConfig(display,spec,choices,choices.size,count)
    val value=IntArray(1)
    choices.filterNotNull().minBy { config ->
        egl.eglGetConfigAttrib(display,config,EGL10.EGL_SAMPLES,value)
        when(value[0]){ 2->0;4->1;0->2;else->3 }
    }
}
internal const val projection="""
    uniform vec4 camera;
    vec4 project(vec3 pt){
        float h=10.3-pt.y, z=pt.z+9.55;
        float w=z+.455*h;
        return vec4((pt.x-camera.x)*1.472/camera.y+camera.z*w,1.34*(.455*z-h)+camera.w*w,.999*w-5.,w);
    }
"""
internal fun compileProgram(vertex:String,fragment:String,vararg attributes:String):Int {
    val ok=IntArray(1)
    fun shader(type:Int,source:String):Int {
        val id=glCreateShader(type)
        glShaderSource(id,source);glCompileShader(id)
        glGetShaderiv(id,GL_COMPILE_STATUS,ok,0)
        check(ok[0]!=0){glGetShaderInfoLog(id)}
        return id
    }
    val id=glCreateProgram()
    val vert=shader(GL_VERTEX_SHADER,vertex)
    val frag=shader(GL_FRAGMENT_SHADER,fragment)
    glAttachShader(id,vert);glAttachShader(id,frag)
    attributes.forEachIndexed { i,name->glBindAttribLocation(id,i,name) }
    glLinkProgram(id); glGetProgramiv(id,GL_LINK_STATUS,ok,0)
    check(ok[0]!=0){glGetProgramInfoLog(id)}
    glDeleteShader(vert);glDeleteShader(frag)
    return id
}

/** The same local coordinate frame and submesh order as art/forge.py. */
internal class Fleet(resources:Resources) {
    private val vertex=projection+"""
        attribute vec3 position;
        attribute vec4 normalAO, pigment;
        uniform vec4 pose, attachment, suspension;
        uniform vec3 enamel;
        varying mediump vec3 base, N, look, local;
        varying mediump vec4 finish;
        void main(){
            vec3 pt=position,n=normalAO.xyz;local=position;
            float roll=attachment.w;
            float pivot=suspension.w>0.5 ? .89 : .51;
            mat2 wheel=mat2(cos(roll),-sin(roll),sin(roll),cos(roll));
            pt.yz=wheel*(pt.yz-vec2(pivot,0.))+vec2(pivot,0.);
            n.yz=wheel*n.yz;
            pt+=attachment.xyz;
            mat2 tilt=mat2(cos(suspension.x),sin(suspension.x),-sin(suspension.x),cos(suspension.x));
            pt.xy=tilt*pt.xy;
            n.xy=tilt*n.xy;
            mat2 yaw=mat2(cos(pose.z),-sin(pose.z),sin(pose.z),cos(pose.z));
            pt.xz=yaw*pt.xz;
            n.xz=yaw*n.xz;
            pt=pt*pose.w+vec3(pose.x,suspension.y,pose.y);
            N=n;
            look=vec3(camera.x,10.3,-9.55)-pt;
            float k=pigment.a;
            base=(abs(k-1.)<.25 ? enamel : pigment.rgb/255.);
            finish=vec4(k,normalAO.w,suspension.z,smoothstep(29.,82.,pt.z));
            gl_Position=project(pt);
        }
    """
    private val frag="""
        precision mediump float;
        varying vec3 base, N, look, local;
        uniform sampler2D wear;
        uniform vec3 lightTint;
        uniform vec4 blast;
        uniform highp vec4 pose;
        varying vec4 finish;
        void main(){
            vec3 n=normalize(N),v=normalize(look),l=normalize(vec3(.57,.61,.56));
            float k=floor(finish.x+.5);
            float ndl=max(0.,dot(n,l));
            float sky=.5+.5*n.y;
            float edge=pow(1.-clamp(dot(n,v),0.,1.),3.);
            vec3 ref=reflect(-v,n);
            float spec=pow(max(0.,dot(n,normalize(l+v))),32.);
            vec3 c=base*(mix(vec3(.48,.34,.32),vec3(.79,.84,.96),sky)+vec3(.62,.43,.19)*ndl);
            float reflectivity=k==4. ? .08 : (k==3. ? .49 : .16);
            c+=reflectivity*(spec*vec3(1.6,1.24,.76)+edge*vec3(.54,.61,.71)+.17*smoothstep(.5,.85,ref.y));
            if(k==5.){
                c=mix(vec3(.022,.091,.156),vec3(.127,.244,.318),smoothstep(-.53,.84,ref.y));
                c+=vec3(.36,.51,.68)*smoothstep(.81,.86,ref.y)+vec3(1.,.68,.28)*spec;
                c+=vec3(.05,.099,.12)*smoothstep(.18,.43,ref.x+ref.z*.22);
            }
            if(k<1.5 || k==3.){
                vec2 uv=local.xz+vec2(.46,.81)*local.y;
                vec3 fields=texture2D(wear,uv*.176).rgb;
                vec3 detail=texture2D(wear,uv*1.34).rgb;
                if(k==1.){
                    float pigment=fields.g*.64+fields.b*.36+.07*(detail.b-.5);
                    float camo=smoothstep(.48,.52,pigment);
                    float oxide=smoothstep(.64,.675,pigment);
                    c*=mix(vec3(1.02),vec3(.63,.69,.61),camo);
                    c*=mix(vec3(1.),vec3(.48,.48,.55),oxide);
                    float chip=smoothstep(.81,.935,detail.r)*smoothstep(.4,.68,fields.r);
                    c=mix(c,vec3(.23,.204,.167),chip*.87);
                }
                c*=.746+.34*detail.g+.16*fields.r;
                float dust=clamp(1.37-local.y,0.,1.)*(.13+.43*detail.r);
                c=mix(c,vec3(.52,.424,.318),dust);
            }
            c*=finish.y*lightTint;
            vec2 delta=pose.xy-blast.xy;
            c+=blast.z*vec3(.91,.39,.082)/(1.+.22*dot(delta,delta));
            if(k==2.) c=base*1.22+vec3(.1);
            c=mix(c,vec3(1.,.76,.48),finish.z);
            gl_FragColor=vec4(mix(c,vec3(.91,.64,.46),finish.w),1.);
        }
    """
    private val id=compileProgram(vertex,frag,"position","normalAO","pigment")
    private val cam=glGetUniformLocation(id,"camera")
    private val pose=glGetUniformLocation(id,"pose")
    private val mount=glGetUniformLocation(id,"attachment")
    private val paint=glGetUniformLocation(id,"enamel")
    private val suspension=glGetUniformLocation(id,"suspension")
    private val tint=glGetUniformLocation(id,"lightTint")
    private val wear=glGetUniformLocation(id,"wear")
    private val blast=glGetUniformLocation(id,"blast")
    private val buffers=IntArray(13)
    private val sizes=IntArray(13)
    init {
        val data=resources.assets.open("fleet.bin").use { it.readBytes() }
        val buf=ByteBuffer.allocateDirect(data.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.put(data).rewind()
        glGenBuffers(buffers.size,buffers,0)
        for(i in buffers.indices){
            val len=buf.int
            check(len%60==0 && len in 1..buf.remaining())
            glBindBuffer(GL_ARRAY_BUFFER,buffers[i])
            glBufferData(GL_ARRAY_BUFFER,len,buf,GL_STATIC_DRAW)
            sizes[i]=len/20
            buf.position(buf.position()+len)
        }
        check(!buf.hasRemaining())
        glBindBuffer(GL_ARRAY_BUFFER,0)
        val samples=IntArray(1);glGetIntegerv(GL_SAMPLES,samples,0)
        Log.i("Dustline","Fleet ready. MSAA samples ${samples[0]}")
    }
    private fun part(i:Int,x:Float=0f,z:Float=0f,spin:Float=0f) {
        glUniform4f(mount,x,0f,z,spin)
        glBindBuffer(GL_ARRAY_BUFFER,buffers[i])
        glVertexAttribPointer(0,3,GL_FLOAT,false,20,0)
        glVertexAttribPointer(1,4,GL_BYTE,true,20,12)
        glVertexAttribPointer(2,4,GL_UNSIGNED_BYTE,false,20,16)
        glDrawArrays(GL_TRIANGLES,0,sizes[i])
    }
    fun draw(r:Run,view:FloatArray){
        glUseProgram(id);glUniform4fv(cam,1,view,0)
        glEnableVertexAttribArray(2)
        glUniform1i(wear,4)
        val flare=r.blasts.lastOrNull()
        if(flare!=null)glUniform4f(blast,flare.x,flare.z,(1f-flare.age*2.25f).coerceAtLeast(0f),0f)
        else glUniform4f(blast,0f,0f,0f,0f)
        when(r.region){
            1,5->glUniform3f(tint,.93f,.99f,1.09f)
            2,7->glUniform3f(tint,.67f,.78f,.99f)
            9,4->glUniform3f(tint,1f,.76f,.66f)
            3->glUniform3f(tint,.83f,.98f,.87f)
            else->glUniform3f(tint,1f,.95f,.91f)
        }
        if(r.hull>0){
            glUniform4f(pose,r.x,0f,r.lean,1f)
            when(r.region){
                1,7 -> glUniform3f(paint,.76f,.787f,.77f)
                3,6 -> glUniform3f(paint,.581f,.584f,.405f)
                else -> glUniform3f(paint,.807f,.705f,.485f)
            }
            glUniform4f(suspension,0f,0f,0f,0f)
            for(j in -1..1)part(0,z=j*1.24f,spin=r.distance/.51f)
            val recoil=((r.fire/r.interval-.57f)*.36f).coerceAtLeast(0f)
            glUniform4f(suspension,r.lean*.31f,kotlin.math.sin(r.distance*1.8f)*.014f,
                if(r.immunity>.05f && (r.immunity*8).toInt()%2==1).42f else 0f,0f)
            part(1)
            for(j in 0 until r.guns)part(2,x=(j-(r.guns-1)*.5f)*.47f,z=-recoil)
            if(r.rockets>0)part(3)
        }
        for(e in r.targets){
            val t=e.type
            if(t.crate || t==UnitType.MINE || t==UnitType.INTEL)continue
            if(t==UnitType.SOLDIER){
                val stride=kotlin.math.sin(e.age*10.4f+e.seed*6.28f)
                glUniform4f(pose,e.x,e.z,((r.x-e.x)/e.z.coerceAtLeast(4f)).coerceIn(-.5f,.5f)*-1,1.08f)
                glUniform3f(paint,.38f,.42f,.29f)
                glUniform4f(suspension,.027f*stride,.04f*abs(stride),if(e.flash>0).84f else 0f,1f)
                part(9)
                part(10,-.124f,spin=stride*.48f)
                part(10,.124f,spin=-stride*.48f)
                continue
            }
            val boss=t==UnitType.BOSS
            val scale=when(t){ UnitType.BOSS->1.64f;UnitType.BUGGY->.73f;else->.94f }
            val drone=t==UnitType.DRONE
            glUniform4f(pose,e.x,e.z,if(drone)0f else 3.14159f,scale)
            glUniform4f(suspension,0f,0f,if(e.flash>0).6f else 0f,0f)
            when(t){
                UnitType.TANK->glUniform3f(paint,.41f,.47f,.32f)
                UnitType.APC->glUniform3f(paint,.40f,.46f,.42f)
                UnitType.BOSS->glUniform3f(paint,.54f,.32f,.22f)
                UnitType.FUEL->glUniform3f(paint,.58f,.47f,.347f)
                else->glUniform3f(paint,.486f,.427f,.346f)
            }
            if(drone){part(7);continue}
            if(t==UnitType.TANK || boss)part(8) else part(5)
            if(t==UnitType.APC)part(11)
            if(t==UnitType.BUGGY)part(12)
            if(t==UnitType.FUEL)part(4)
            if(t==UnitType.TANK || boss){
                part(6)
                if(boss){part(3);part(2,-.39f);part(2,.39f)} else part(2)
            }
        }
        glDisableVertexAttribArray(2);glBindBuffer(GL_ARRAY_BUFFER,0)
    }
}
