package com.trae.pico.christmas.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import com.pico.spatial.tracking.hand.*
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.hmd.*
import kotlinx.coroutines.yield
import kotlin.math.*

private const val TAG = "Northlight"
private const val ROUND = WhaleRound.DURATION
private const val TAU = 6.2831853f
private fun ease(x:Float):Float {
    val t=x.coerceIn(0f,1f)
    return t*t*(3-2*t)
}
private fun Entity.pose(p:Vector3, scale:Float=1f, yaw:Float=0f, tilt:Float=0f) {
    components[TransformComponent::class.java]?.apply {
        setPosition(p)
        setScaleVector(Vector3(scale,scale,scale))
        setEulerAngles(EulerAngles(0f,yaw,tilt))
    }
}
private fun Entity.hide() = pose(Vector3(0f,-10f,0f),.001f)
private val fingertips=intArrayOf(5,10,15,20,25)
private class Catcher(val star:Entity,val tips:List<Entity>,val halos:List<Entity>,
                      val trail:List<Entity>,val sparks:List<Entity>) {
    private val samples=Array(trail.size){Vector3.ZERO}
    private var sampled=-1f
    fun clearHand(){
        tips.forEach { it.hide() }
        halos.forEach { it.hide() }
        trail.forEach { it.hide() }
        sampled=-1f
    }
    fun lightHand(pose:HandPose?,t:Float,yaw:Float){
        val joints=pose?.handJoints
        val index=joints?.getOrNull(10)?.position
        if(index==null){clearHand();return}
        tips.forEachIndexed { i,tip ->
            val p=joints.getOrNull(fingertips[i])?.position
            if(p==null){
                tip.hide()
                halos.getOrNull(i)?.hide()
            }else{
                tip.pose(p,if(i<2) .74f else .37f)
                halos.getOrNull(i)?.components?.get(TransformComponent::class.java)?.apply {
                    setPosition(p)
                    val r=if(held) .021f else .014f
                    setScaleVector(Vector3(r,r,r))
                    setEulerAngles(EulerAngles(90f,yaw,0f))
                }
            }
        }
        // Sample by time so the trail length is independent of display refresh rate.
        if(sampled<0 || t-sampled>.15f || Vector3.distance(index,samples[0])>.14f){
            samples.fill(index)
            sampled=t
        }else if(t-sampled>=.032f){
            for(i in samples.lastIndex downTo 1)samples[i]=samples[i-1]
            samples[0]=index
            sampled=t
        }
        trail.forEachIndexed { i,spark ->
            val p=samples[i]
            if(Vector3.distance(p,index)<.007f)spark.hide()
            else spark.pose(p+Vector3.UP*(.002f*sin(13*t+i*2f)),.43f*(1f-i.toFloat()/trail.size))
        }
    }
    var closed=false
    var held=false
    var grab=Vector3.ZERO
    var last=Vector3.ZERO
    var lastSeen=-10f
    var launch=-10f
    var from=Vector3.ZERO
    var aim=Vector3.ZERO
    var route=StarTarget.WHALE
    var good=false
    var requireOpen=false
    var flying=false
}
class ChristmasScene(private val context:android.content.Context) {
    private val boxes=mutableListOf<Pair<Entity,Entity>>()
    private lateinit var robot:Entity
    private lateinit var pieces:List<Entity>
    private lateinit var fountain:Entity
    private lateinit var shadow:Entity
    private lateinit var carriageShadow:Entity
    private lateinit var cabinShadow:Entity
    private lateinit var pineShadow:Entity
    private lateinit var keyLight:Entity
    private lateinit var pool:Entity
    private lateinit var lamp:Entity
    private lateinit var forge:Entity
    private var swimController:com.pico.spatial.core.ecs.animation.AnimationPlaybackController?=null
    private var lastCheck=-10f
    private lateinit var train:Entity
    private lateinit var rail:Entity
    private var ready=false
    private val starts=arrayOfNulls<Vector3>(2)
    private val dots=mutableListOf<Entity>()
    private val teach=mutableListOf<Entity>()
    private var focus=-1f
    private var opened=-1f
    private val unlock=FloatArray(6){-1f}
    private fun growth(i:Int,t:Float)=if(unlock[i]<0f)0f else ease((t-unlock[i])/.74f)
    private fun toys(t:Float,home:Vector3,age:Float) {
        val a=baseYaw
        val deg=a*57.29578f
        val base=home+offset(0f,-.716f,-2.14f,a)
        val track=growth(3,t)
        val engine=t-routeTimes[StarTarget.TRAIN.ordinal]
        val surge=if(engine<1.4f)sin(PI.toFloat()*engine/1.4f) else 0f
        val theta=if(unlock[3]<0f)0f else (t-unlock[3])*1.24f-2.5f+.31f*surge
        rail.pose(base,max(.001f,track),deg)
        train.pose(base+offset(.89f*sin(theta)*track,.012f,.89f*cos(theta)*track,a),max(.001f,.228f*track),deg+theta*57.29578f)
        pool.pose(base+Vector3.UP*(-.028f),max(.001f,1.25f*track),deg)
        val spot=base+offset(.89f*sin(theta)*track,-.013f,.89f*cos(theta)*track,a)
        carriageShadow.pose(spot,max(.001f,.29f*track),deg)
        lamp.pose(spot+offset(.204f*track*cos(theta),.011f,-.204f*track*sin(theta),a),max(.001f,.213f*track*(1f+surge)),deg)
        val ageBot=if(unlock[4]<0f)-1f else t-unlock[4]
        if(ageBot<0f){
            robot.hide();forge.hide();shadow.hide()
        } else {
            val fly=ease(ageBot/1.63f)
            val land=ease((ageBot-5.44f)/1.12f)
            val float=sin(t*4f)
            val dock=base+offset(-.66f,.014f,.25f,a)
            val middle=home+offset(-.29f,-.407f+.017f*float,-1.72f,a)
            val point=Vector3.lerp(Vector3.lerp(base+offset(.29f,0f,.365f,a),middle,fly),dock,land)
            val size=(.49f-.108f*land)*ease(ageBot/.68f)
            val wobble=sin(t*2f)
            robot.pose(point,max(.001f,size),deg+land*22f+(10f-7f*land)*wobble,land*(1-land)*7f*float)
            shadow.pose(dock-Vector3.UP*.003f,max(.001f,.205f*land),deg)
            forge.pose(point+offset(0f,size*.49f,-.19f,a),max(.001f,size*2.39f*(1-land)),deg,ageBot*73f)
            pieces.forEachIndexed { i,part ->
                val thetaPart=i*2.4f+ageBot*1.9f
                val order=when(i){0->0;1->8;8->1;else->i}
                val phase=(ageBot-1.46f-order*.298f)/.68f
                val free=1-ease(phase)
                val r=(if(i==0).24f else .79f)*free
                val lift=when(i){1->.77f;6,7->.11f;else->.41f}
                val bounce=if(phase in 1f..1.4f).039f*sin((phase-1)*7.854f) else 0f
                val scalePart=1-.28f*free
                part.pose(Vector3(r*cos(thetaPart),r*sin(thetaPart)*.72f+lift*(1-scalePart)+bounce,.32f*free*sin(thetaPart*2)),scalePart,free*(180f+95f*i),free*38f*cos(thetaPart))
            }
        }
        val flare=ease((age-.15f)/.65f)*(1-ease((age-1.03f)/1.24f))
        fountain.pose(home+offset(0f,-.076f-.171f*ease(age/.89f),-.831f,a),max(.001f,flare*.74f),deg+age*22f)
        boxes.forEachIndexed { i,(box,lid) ->
            val hero=i==0
            val up=if(hero)ease((age-.18f)/.85f) else growth(i,t)
            val gone=if(hero)ease((age-1.2f)/.66f) else up
            val p=if(hero) home+offset(0f,-.044f+.012f*sin(t*3)-.31f*up,-.88f+.1f*up,a)
                else base+offset((i-3)*.29f,-.038f+.022f*sin(t*2+i),.32f+.045f*abs(i-3),a)
            val size=max(.001f,(if(hero).275f else .149f)*(1-gone))
            val sway=if(hero) 17f+4f*sin(t*1.3f) else 13f*sin(t*1.3f+i)
            val turn=deg+sway+(if(hero && age in 0f.. .3f)9f*sin(age*65) else 0f)
            box.pose(p,size,turn)
            lid.pose(p+offset(.54f*up,.468f*size+.46f*up+.26f*sin(3.14159f*up),-.09f*up,a),max(.001f,size*(1-ease((up-.53f)/.47f))),turn+180*up,-175f*up)
        }
    }
    private val hands=HandTrackingProvider()
    private val head=HMDTrackingProvider()
    private val roots=mutableListOf<Entity>()
    private val players=mutableListOf<Catcher>()
    private lateinit var snow:Entity
    private lateinit var snowDust:List<Entity>
    private lateinit var sledTrail:List<Entity>
    // Three independent world anchors. All lie in front of the original seated pose.
    private lateinit var express:Entity
    private lateinit var bell:Entity
    private lateinit var bridge:Entity
    private lateinit var crossing:Entity
    private lateinit var beacon:Entity
    private val routeTimes=FloatArray(3){-100f}
    private val routeNames=arrayOf("星鲸","列车","金铃")
    private val anchors=Array(3){Vector3.ZERO}
    private val seals=mutableListOf<Entity>()
    private val badges=mutableListOf<Entity>()
    private val badgeTextures=mutableListOf<TextureResource>()
    private var bridgeAt=-100f
    private var chimes:RouteChimes?=null
    private val show=StarShowFx()
    private val fxOut=FloatArray(4)
    private val visible=BooleanArray(110)
    private val landAt=FloatArray(2){-100f}
    private val landKind=IntArray(2)
    private val landPos=Array(2){Vector3.ZERO}
    private fun idlePin(i:Int) {
        if(visible[i]){dust[i].hide();visible[i]=false}
    }
    private fun effect(kind:Int,age:Float,start:Int,count:Int,where:Vector3) {
        for(j in 0 until count){
            val i=start+j
            if(show.burst(kind,age,j,count,fxOut)){
                dust[i].pose(where+offset(fxOut[0],fxOut[1],fxOut[2],baseYaw),fxOut[3])
                visible[i]=true
            } else idlePin(i)
        }
    }
    private fun routeFx(t:Float,home:Vector3,finish:Float) {
        val age=t-bridgeAt
        if(age in 0f..2.6f) {
            effect(4,age,0,110,home+offset(0f,.14f,-1.48f,baseYaw))
        } else if(finish>0f) {
            dust.forEachIndexed { i,e ->
                val q=TAU*i/110f
                val x=.435f*sin(q)*sin(q)*sin(q)
                val y=.371f+.024f*(13*cos(q)-5*cos(2*q)-2*cos(3*q)-cos(4*q))
                val rise=ease((finish*1.41f-(i%11)*.04f).coerceIn(0f,1f))
                e.pose(home+offset(x*rise,y*rise,-1.73f,baseYaw),.001f+rise*(2.25f+.53f*sin(i*37f+4*t)))
                visible[i]=true
            }
        } else {
            for(hand in 0..1) {
                val elapsed=t-landAt[hand]
                if(elapsed<1.16f)effect(landKind[hand],elapsed,hand*54,54,landPos[hand])
                else if(hand==0 && t-landAt[1]>=1.16f)effect(6,t,0,54,target)
                else for(j in 0 until 54)idlePin(hand*54+j)
            }
            idlePin(108);idlePin(109)
        }
    }

    // No per-frame model loads. The miniature is a target, not the full unlock train.
    private fun signals(t:Float,home:Vector3,age:Float) {
        val a=baseYaw
        val deg=a*57.29578f
        val enter=.001f+ease((age-2.77f)/.72f)
        val left=t-routeTimes[StarTarget.TRAIN.ordinal]
        val right=t-routeTimes[StarTarget.BELL.ordinal]
        val rush=if(left<1.16f)sin(PI.toFloat()*left/1.16f) else 0f
        val sway=if(right<1.4f)sin(14f*right)*(1f-right/1.4f) else 0f
        val trainMark=home+offset(-Starway.OFFSET+.088f*rush,.045f+.014f*sin(t*2f)+.037f*rush,-Starway.DEPTH,a)
        val bellMark=home+offset(Starway.OFFSET+.049f*sway,.049f+.017f*sin(t*2.2f+2f),-Starway.DEPTH,a)
        anchors[StarTarget.WHALE.ordinal]=target
        anchors[StarTarget.TRAIN.ordinal]=trainMark
        anchors[StarTarget.BELL.ordinal]=bellMark
        express.pose(trainMark,enter*(.91f+.14f*rush),deg+10f,7f*rush)
        bell.pose(bellMark,enter*(.91f+.11f*abs(sway)),deg-16f,29f*sway+3f*sin(2.5f*t))
        if(rush>0f)beacon.pose(trainMark+offset(.126f,.015f,.006f,a),.047f*rush,deg,135f*left)
        else beacon.hide()
        for(i in 0..2) {
            val pos=anchors[i]
            val selected=players.any{it.held && it.route.ordinal==i}
            val win=routeTimes[i]>-1f
            val glow=if(selected)1.17f else 1f
            val x=when(i){1->-Starway.OFFSET;2->Starway.OFFSET;else->0f}
            val z=if(i==0)-1.57f else -Starway.DEPTH
            val labelPos=home+offset(x,if(i==0)-.255f else -.152f,z+.055f,a)
            if(!ended)badges[i].pose(labelPos,enter*glow,deg-atan2(x,-z)*57.29578f) else badges[i].hide()
            if(win)seals[i].pose(if(ended)pos+offset(0f,.17f,.12f,a) else labelPos+offset(0f,.068f,.012f,a),
                .053f+.005f*sin(t*4f+i),deg,8f*sin(3*t))
            else seals[i].hide()
        }
        if(!way.routes.finale){bridge.hide();crossing.hide();return}
        val elapsed=t-bridgeAt
        val base=home+offset(0f,-.486f,-1.67f,a)
        bridge.pose(base,.001f+ease(elapsed/.73f),deg)
        val phase=((elapsed-.69f).coerceAtLeast(0f)%5f)/3.5f
        if(phase in .001f..1f) {
            val u=2f*phase-1
            val size=.53f*ease(phase*8)*ease((1-phase)*8)
            crossing.pose(base+offset(.75f*u,.057f+.109f*(1-u*u),.01f,a),max(.001f,size),deg,-16f*u)
        } else crossing.hide()
    }
    private fun aimRoute(g:Catcher):String {
        val lateral=Vector3.dot(g.last-g.grab,offset(1f,0f,0f,baseYaw))
        val err=abs(Starway.error(g.route,lateral))
        val wave=round.wave(now)
        if(wave>1 && err>(if(wave==2).69f else .47f))return "侧移过多  ·  往中间收一点"
        val bonus=way.routes.nextBonus(g.route)
        val path=when(g.route){
            StarTarget.WHALE -> if(bonus>0)"回到星鲸" else "星鲸  ·  抬手松开"
            StarTarget.TRAIN -> "列车  ·  连投提速"
            StarTarget.BELL -> "金铃  ·  双星加成"
        }
        return if(bonus==0)path else "$path   +$bonus"
    }

    private lateinit var plume:Entity
    private lateinit var nova:Entity
    private val rings=mutableListOf<Entity>()
    private val dust=mutableListOf<Entity>()
    private lateinit var island:Entity
    private lateinit var deer:Entity
    private lateinit var tree:Entity
    private lateinit var house:Entity
    private lateinit var sled:Entity
    private lateinit var board:Entity
    private lateinit var ink:UnlitMaterial
    private var lastText=""
    private var active=false
    private var requested=false
    private var center:Vector3?=null
    private var eye=Vector3.ZERO
    private var yaw=0f
    private var baseYaw=0f
    private var target=Vector3.ZERO
    private var way=Starway()
    private val round get()=way.round
    private val score get()=way.score
    private val combo get()=round.combo
    private val feeds get()=round.feeds
    private var replay=Array(2){ReplayLatch()}
    private var finalAt=-1f
    private lateinit var polaris:Entity
    private var crownAt=-1f
    private var effectAt=-20f
    private var feedback=""
    private var noticeUntil=-1f
    private val gifts=listOf("","松林与驯鹿","雪屋亮灯","午夜列车","发条伙伴","飞天雪橇")
    private val fairyLights=mutableListOf<Entity>()
    private var boardTexture:TextureResource?=null
    private fun guide(t:Float,message:String) {
        if(t<noticeUntil || t-hit<.68f)return
        feedback=message
        noticeUntil=t+1.37f
    }
    private var best=0
    private var hit=-20f
    private var burst=Vector3.ZERO
    private var text=""
    private var ended=false
    private var sound:android.media.MediaPlayer?=null
    private val epoch=java.lang.System.nanoTime()
    private val now get()=(java.lang.System.nanoTime()-epoch)*1e-9f
    private var nextCheck=-1f
    private var pendingSince=-1f
    private var trackingHint="正在连接手部追踪"
    private fun track() {
        val t=now
        if(t<nextCheck)return
        nextCheck=t+1f
        val permission="com.picovr.permission.HAND_TRACKING"
        if(context.checkSelfPermission(permission)!=0) {
            if(active || pendingSince>=0f)runCatching { hands.stop() }
            active=false
            pendingSince=-1f
            trackingHint="请在应用权限中允许手部追踪"
            if(!requested) {
                val owner=generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
                    .filterIsInstance<android.app.Activity>().firstOrNull()
                if(owner!=null) {
                    requested=true
                    runCatching { owner.requestPermissions(arrayOf(permission),74) }
                        .onFailure { Log.w(TAG,"Hand permission request failed",it) }
                }
            }
            return
        }
        trackingHint="正在连接手部追踪"
        runCatching {
            when(hands.state) {
                DataProvider.State.STARTED -> { active=true;pendingSince=-1f;return }
                DataProvider.State.PENDING -> {
                    active=false
                    if(pendingSince<0f)pendingSince=t
                    if(t-pendingSince<6f)return
                    hands.stop()
                    pendingSince=-1f
                }
                else -> active=false
            }
            when(hands.supportState) {
                DataProvider.SupportState.NOT_IN_FULL_SPACE -> {
                    trackingHint="请返回全空间模式"; return
                }
                DataProvider.SupportState.DEVICE_NOT_SUPPORTED -> {
                    trackingHint="此设备不支持手部追踪"; return
                }
                else -> Unit
            }
            val result=hands.start()
            active=result==DataProvider.StartResult.SUCCESS
            pendingSince=if(active)-1f else t
            Log.i(TAG,"Hand tracking: $result")
        }.onFailure {
            active=false
            nextCheck=t+3f
            Log.w(TAG,"Retrying hand tracking",it)
        }
    }

    // Draw only when integer time or game state changes. The upper lane stays visible
    // through feedback so reading a hint never hides the score or the clock.
    private fun label(s:String,stats:String="",stamps:Int=-1) {
        val key="$s/$stats/$stamps"
        if(key==lastText)return
        val b=Bitmap.createBitmap(896,132,Bitmap.Config.ARGB_8888)
        val c=Canvas(b)
        c.drawColor(0xff08182f.toInt())
        val gold=0xffffcf79.toInt()
        val mint=0xff92f3e8.toInt()
        val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color=gold
            style=Paint.Style.STROKE
            strokeWidth=2.6f
            textAlign=Paint.Align.CENTER
            isFakeBoldText=true
        }
        c.drawRoundRect(5f,5f,891f,127f,24f,24f,pen)
        fun line(value:String,y:Float,size:Float,tint:Int) {
            pen.style=Paint.Style.FILL
            pen.textSize=size
            pen.textSize*=min(1f,811f/pen.measureText(value))
            pen.color=tint
            c.drawText(value,448f,y-(pen.ascent()+pen.descent())/2,pen)
        }
        if(stats.isNotEmpty()){
            line(stats,36f,36f,mint)
            if(stamps>=0)for(i in 0..4) {
                val x=84f+147f*i
                pen.color=if(i<stamps)gold else 0xff39546d.toInt()
                c.drawRoundRect(x,60f,x+139f,65f,2.5f,2.5f,pen)
            }
            line(s,93f,40f,0xffffe4b1.toInt())
        }else line(s,66f,47f,gold)
        val next=TextureResource.create(b)
        ink.setBaseColorTexture(next)
        boardTexture?.close()
        boardTexture=next
        lastText=key
    }
    suspend fun build(c:SpatialViewContent) {
        head.start()
        track()
        fun attach(e:Entity):Entity {
            e.hide()
            roots.add(e)
            c.addEntity(e)
            return e
        }
        fun mat(r:Float,g:Float,b:Float)=UnlitMaterial.create().apply { setBaseColor(Color4(r,g,b,1f)) }
        keyLight=attach(Entity().apply {
            components.set(DirectionalLightComponent(Color4(1f,.78f,.55f,1f),820f,true))
        })
        val reflections=attach(Entity())
        reflections.pose(Vector3.ZERO)
        TextureResource.load("winter.ktx",LoadType.FROM_ASSETS).use { texture ->
            val source=ImageBasedLightSource.Single(texture)
            reflections.components.set(ImageBasedLightComponent(source,8.5f))
            reflections.components.set(StageEnvironmentLightingComponent(source,4f))
        }
        fun shade(node:Entity,metal:Boolean) {
            if(node.components[ModelComponent::class.java]!=null){
                node.components.set(DynamicShadowComponent(true,true,false))
                if(metal)node.components.set(ImageBasedLightReceiverComponent(reflections))
                else node.components.set(EnvironmentLightingSettingsComponent(.38f))
            }
            node.getChildren().forEach { shade(it,metal) }
        }
        val metals=setOf("star","rail","clockwork")
        val solids=metals+setOf("house","tree","village","sled","deer","train","parcel","bow")
        suspend fun model(name:String):Entity {
            val e=Entity()
            e.addChild(context.assets.open("$name.glb").use { Entity.loadSuspend(it,ModelFormat.GLTF) })
            if(name in solids)shade(e,name in metals)
            yield()
            return e
        }
        ink=mat(1f,1f,1f)
        label("午夜玩具奇境    ✦    正在上发条")
        board=attach(ModelEntity(MeshResource.createBox(Vector3(1.02f,.151f,.002f),.0009f),ink))
        val h=head.latestData?.hmdPose
        board.pose(Vector3(0f,h?.position?.y?:1.65f,-1.8f))
        express=attach(model("polar_express"))
        crossing=attach(model("polar_express"))
        bell=attach(model("noel_bell"))
        bridge=attach(model("star_bridge"))
        beacon=attach(model("star"))
        chimes=RouteChimes(context)
        val titles=arrayOf("中   星鲸","左   列车","右   金铃")
        val accents=intArrayOf(0xffb6e0ff.toInt(),0xff88f9e4.toInt(),0xffffd27a.toInt())
        val plate=MeshResource.createBox(Vector3(.282f,.076f,.002f),.0009f)
        for(i in 0..2) {
            seals.add(attach(model("star")))
            val b=Bitmap.createBitmap(260,70,Bitmap.Config.ARGB_8888)
            val c=Canvas(b)
            c.drawColor(0xff0b1c35.toInt())
            val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color=accents[i];style=Paint.Style.STROKE;strokeWidth=2.5f
                textAlign=Paint.Align.CENTER;isFakeBoldText=true;textSize=39f
            }
            c.drawRoundRect(4f,4f,256f,66f,13f,13f,pen)
            pen.style=Paint.Style.FILL
            c.drawText(titles[i],130f,35f-(pen.ascent()+pen.descent())/2,pen)
            val tex=TextureResource.create(b)
            badgeTextures.add(tex)
            val material=mat(1f,1f,1f).apply { setBaseColorTexture(tex) }
            badges.add(attach(ModelEntity(plate,material)))
        }
        polaris=attach(model("star"))
        plume=attach(model("river"))
        nova=attach(model("nova"))
        island=Entity()
        val whale=Entity()
        val rig=context.assets.open("leviathan.glb").use { Entity.loadSuspend(it,ModelFormat.GLTF) }
        shade(rig,false)
        whale.addChild(rig)
        whale.pose(Vector3(0f,-.372f,0f),.51f)
        island.addChild(whale)
        snow=model("village")
        island.addChild(snow)
        cabinShadow=model("contact")
        pineShadow=model("contact")
        island.addChild(cabinShadow)
        island.addChild(pineShadow)
        tree=model("tree")
        house=model("house")
        deer=model("deer")
        listOf(tree,house,deer).forEach { island.addChild(it) }
        attach(island)
        sled=attach(model("sled"))
        repeat(6){ boxes.add(attach(model("parcel")) to attach(model("bow"))) }
        rail=attach(model("rail"))
        robot=attach(model("clockwork"))
        pieces=(0..8).mapNotNull { robot.findEntity("Tin$it") }
        Log.i(TAG,"Found parts="+pieces.size)
        pool=attach(model("pool"))
        shadow=attach(model("contact"))
        carriageShadow=attach(model("contact"))
        lamp=attach(model("lamp"))
        forge=attach(model("forge"))
        fountain=attach(model("streamers"))
        train=attach(model("train"))
        val pin=MeshResource.createSphere(.004f)
        val gold=mat(1f,.65f,.17f)
        val pearl=mat(.91f,.94f,1f)
        val mint=mat(.23f,.72f,.87f)
        repeat(64){ dots.add(attach(ModelEntity(pin,if(it%3==0)pearl else gold))) }
        teach.add(attach(model("teachL")))
        teach.add(attach(model("teachR")))
        val champagne=mat(1f,.84f,.51f)
        snowDust=List(26){i ->
            ModelEntity(pin,if(i%3==0)pearl else champagne).also { snow.addChild(it) }
        }
        sledTrail=List(22){i -> attach(ModelEntity(pin,if(i%5==0)champagne else gold)) }
        repeat(2){
            rings.add(attach(model("nimbus")))
            val star=attach(model("star"))
            players.add(Catcher(star,
                List(5){attach(ModelEntity(pin,champagne))},
                List(2){attach(model("lamp"))},
                List(7){attach(ModelEntity(pin,if(it%3==0)champagne else gold))},
                List(4){attach(ModelEntity(pin,gold))}))
        }
        repeat(28) { i ->
            val u=i/28f
            val r=.42f*(1-u)+.05f
            val light=ModelEntity(pin,when(i%4){0->mint;1->pearl;else->gold})
            fairyLights.add(light)
            light.pose(Vector3(r*cos(25*u),.12f+.8f*u,r*sin(25*u)),3.5f)
            tree.addChild(light)
        }
        repeat(110) {
            dust.add(attach(ModelEntity(pin,when(it%5){0->mint;1,2->gold;else->pearl})))
            if(it%20==0)yield()
        }
        best=context.getSharedPreferences("whale",0).getInt("best",0)
        val clips=rig.getAnimationResources()
        Log.i(TAG,"Whale clips="+clips.size)
        clips.firstOrNull()?.let { swimController=rig.playAnimation(it.repeat(9999)) }
        Log.i(TAG,"Ready hand hunt")
    }
    private fun offset(x:Float,y:Float,z:Float,a:Float=yaw)=
        Vector3(x*cos(a)+z*sin(a),y,z*cos(a)-x*sin(a))
    private fun award(award:WhaleRound.Award,which:StarTarget,reward:StarRoutes.Reward?,t:Float) {
        val star=award.star
        val player=players[star.hand]
        player.flying=false
        noticeUntil=-1f
        if(star.hit) {
            if(award.feeds<=5)unlock[award.feeds]=t
            val route=checkNotNull(reward)
            val index=which.ordinal
            routeTimes[index]=t
            burst=anchors[index]+offset(0f,0f,.114f,baseYaw)
            landAt[star.hand]=t
            landKind[star.hand]=if(star.twin || award.combo==5)5 else 1+index
            landPos[star.hand]=burst
            if(star.twin || award.combo==5)effectAt=t
            if(route.finale)bridgeAt=t
            chimes?.play(which,route.finale)
            val name=when {
                star.twin -> "双星合击"
                star.result==WhaleRound.Result.PERFECT -> "神投"
                else -> routeNames[index]
            }
            text="$name  ×${award.combo}   +${award.points+route.bonus}"
            if(award.feeds<=5)text+="    "+gifts[award.feeds]
            else if(round.crowned && crownAt<0f) {
                crownAt=t
                effectAt=t
                text="北辰星冠亮了  ·  你为鲸岛点亮了夜空"
            } else if(!round.crowned)text+="   星冠 ${round.fragments}/3"
        } else {
            text=if(star.result==WhaleRound.Result.SHORT)"抛得太轻了  ·  再抬高一点松手"
                else "偏离落点  ·  减少横移再抛"
        }
        hit=t
        Log.i(TAG,"$text feeds=$feeds score=$score")
    }
    private fun restart() {
        ready=false
        starts.fill(null)
        focus=-1f
        opened=-1f
        unlock.fill(-1f)
        hit=-20f
        effectAt=-20f
        noticeUntil=-1f
        finalAt=-1f
        crownAt=-1f
        polaris.hide()
        ended=false
        center=eye
        baseYaw=yaw
        way=Starway()
        routeTimes.fill(-100f)
        landAt.fill(-100f)
        bridgeAt=-100f
        express.hide();bell.hide();bridge.hide();crossing.hide();beacon.hide()
        badges.forEach{it.hide()};seals.forEach{it.hide()}
        replay=Array(2){ReplayLatch()}
        players.forEach { it.held=false;it.closed=false;it.flying=false;it.requireOpen=false;it.launch=-10f }
    }
    private fun input(i:Int,g:Catcher,pinch:HandPinch?,pose:HandPose?,t:Float) {
        val side=2*i-1
        val wave=round.wave(t).toFloat()
        val phase=t*(1.3f+.45f*wave)+i*2.5f
        val spawn=eye+offset(side*(.089f+.013f*wave*sin(phase)),-.085f+.012f*wave*cos(phase),-.53f+.016f*wave*sin(phase*.72f))
        val valid=pose!=null && pinch!=null && Vector3.distance(pinch.pinchPose.position,eye)<1.35f
        g.lightHand(if(valid && !ended)pose else null,t,yaw*57.29578f)
        g.sparks.forEach { it.hide() }
        if(g.held && t-g.lastSeen>.18f) {
            round.drop(i)
            g.held=false
            g.closed=false
            g.requireOpen=true
            guide(t,"手部追踪中断  ·  张开手再捏星星")
        }
        if(valid && !ended) {
            g.lastSeen=t
            val p=pinch!!.pinchPose.position
            if(pinch.pinchValue<.32f)g.requireOpen=false
            if(!g.closed && !g.requireOpen && pinch.pinchValue>.68f) {
                g.closed=true
                if(!g.flying && t-g.launch>1f) {
                    if(Vector3.distance(spawn,p)<.132f && round.grab(i,t)) {
                        g.held=true
                        g.grab=p
                        noticeUntil=-1f
                        Log.i(TAG,"Grab $i")
                    } else guide(t,"没捏到  ·  张开手，靠近星星再捏")
                }
            }
            if(g.closed && pinch.pinchValue<.32f) {
                g.closed=false
                if(g.held) {
                    g.held=false
                    g.from=g.last
                    val delta=g.from-g.grab
                    val along=Vector3.dot(delta,offset(0f,0f,-1f,baseYaw))
                    val lateral=Vector3.dot(delta,offset(1f,0f,0f,baseYaw))
                    way.release(i,t,delta.length(),delta.y,along,lateral)?.let { star ->
                        g.route=way.routes.choose(lateral)
                        g.good=star.hit
                        g.aim=delta
                        g.launch=t
                        g.flying=true
                        Log.i(TAG,"Throw $i result=${star.result} twin=${star.twin}")
                    }
                }
            }
            if(g.held) {
                g.last=p
                g.route=way.routes.choose(Vector3.dot(p-g.grab,offset(1f,0f,0f,baseYaw)))
            }
        }
        val age=t-g.launch
        val u=(age/WhaleRound.FLIGHT).coerceIn(0f,1f)
        val pos=when {
            g.held -> g.last
            g.flying && g.good -> Vector3.lerp(g.from,anchors[g.route.ordinal],u)+Vector3.UP*.165f*sin(PI.toFloat()*u)
            g.flying -> g.from+g.aim*u-Vector3.UP*(u*u*.82f)
            else -> spawn
        }
        val scale=when {
            g.held -> .052f
            g.flying -> .052f*(1-u*.7f)
            ended -> .001f
            else -> .047f*ease((age-WhaleRound.FLIGHT)/.32f)
        }
        rings[i].pose(pos-offset(0f,0f,-.01f),scale*(1.07f+.085f*sin(t*4)),yaw*57.29578f,side*t*33)
        g.star.pose(pos,scale,yaw*57.29578f+24f*sin(phase),sin(phase)*19f+u*360f)
        if(g.held || g.flying) repeat(4){ j ->
            val a=t*9+j*1.57f
            g.sparks[j].pose(pos+offset(.044f*cos(a),.044f*sin(a),.02f*sin(2*a)),.67f)
        }
    }
    private fun winterLights(t:Float,body:Vector3,angle:Float){
        // The bank slopes down toward the tail. Fade each mote at both ends of its rise.
        snowDust.forEachIndexed { i,mote ->
            val phase=(i*.618034f+t*(.31f+.037f*(i%4)))%1f
            val x=-.34f+.59f*(i+.5f)/snowDust.size+.008f*sin(t*1.5f+i*4f)
            val y=.044f-.285f*x-.115f+.053f*phase+.006f*sin(i*7f)
            mote.pose(Vector3(x,y,.122f+.012f*sin(i*1.7f+t)),.001f+(.72f+.14f*(i%3))*sin(phase*3.14159f))
        }
        // Evaluate the same orbit slightly in the past, in the whale's moving frame.
        fun path(time:Float)=body+offset(.58f*cos(time*2),.46f+.09f*sin(time*3),.33f*sin(time*2),angle)
        sled.pose(path(t),max(.001f,.17f*growth(5,t)),angle*57.29578f+90f-t*114.59f)
        sledTrail.forEachIndexed { i,spark ->
            val u=(i+1f)/sledTrail.size
            val past=t-.05f-.32f*u
            val brightness=growth(5,past)*(1f-.82f*u)*(.92f+.18f*sin(6f*t+i*2.4f))
            if(brightness<=0f)spark.hide()
            else spark.pose(path(past)+Vector3.UP*(.006f*u*sin(i*3.7f+t*3f)-.012f*u*u),1.38f*brightness)
        }
    }
    fun tick() {
        track()
        val t=now
        val h=head.latestData?.hmdPose?:return
        eye=h.position
        val v=h.rotation.rotateVector(Vector3(0f,0f,-1f))
        if(abs(v.z)+abs(v.x)>.12f)yaw=atan2(-v.x,-v.z)
        if(center==null){center=eye;baseYaw=yaw}
        val home=center!!
        val facing=Vector3.dot(v,(home+offset(0f,-.044f,-.88f,baseYaw)-eye).normalize())>.966f
        val data=if(active)runCatching { hands.latestData }.getOrNull() else null
        val pinch=listOf(data?.leftPinch,data?.rightPinch)
        if(opened<0f && !ready){
            if(!facing)focus=-1f else if(focus<0f)focus=t
            if(focus>=0f && t-focus>=2.45f)ready=true
        }
        val fill=if(ready)1f else if(focus<0f)0f else ((t-focus)/2.45f).coerceIn(0f,1f)
        var spread=0f
        var caught=0
        if(opened<0f && ready){
            for(i in 0..1){
                val hand=pinch[i]
                val side=2*i-1
                val handle=home+offset(.082f*side,.062f,-.54f,baseYaw)
                if(hand==null || hand.pinchValue<.32f)starts[i]=null
                else if(starts[i]==null && hand.pinchValue>.66f && Vector3.distance(handle,hand.pinchPose.position)<.16f)starts[i]=hand.pinchPose.position
                val origin=starts[i]
                if(origin!=null && hand!=null){
                    caught++
                    spread+=max(0f,side*Vector3.dot(hand.pinchPose.position-origin,offset(1f,0f,0f,baseYaw)))
                }
            }
            if(caught==2 && spread>.119f){
                opened=t
                Log.i(TAG,"Ribbon pulled spread=$spread")
                sound=android.media.MediaPlayer.create(context,com.trae.pico.christmas.R.raw.stardust)
                sound?.apply { isLooping=true;setVolume(.57f,.57f);start();Log.i(TAG,"Music Stardust duration=$duration") }
            }
        }
        teach.forEach { it.hide() }
        dots.forEach { it.hide() }
        if(opened<0f){
            val loop=(t-focus-2.45f)%2.5f
            val demo=ease((loop-.6f)/1.05f)*(1-ease((loop-1.95f)/.5f))
            if(!ready){
                dots.forEachIndexed { j,e ->
                    val q=TAU*j/dots.size
                    e.pose(home+offset(.264f*sin(q),.264f*cos(q)-.035f,-.893f,baseYaw),if(j<=fill*dots.size)1.48f else .36f)
                }
            } else for(i in 0..1){
                val side=2*i-1
                val p=home+offset(.082f*side,.062f,-.54f,baseYaw)
                val end=if(starts[i]!=null)pinch[i]!!.pinchPose.position else p+offset(side*.132f*demo,0f,0f,baseYaw)
                teach[i].pose(end,.75f,baseYaw*57.29578f)
                for(j in 0..19){
                    val r=j/19f
                    dots[20*i+j].pose(Vector3.lerp(p,end,r)+Vector3.UP*(.008f*sin(r*3.14f)),if(j==19)1.63f else .62f)
                }
                rings[i].pose(p,.027f,baseYaw*57.29578f,side*t*42)
            }
        }
        if(t-lastCheck>3f && t<130f){
            lastCheck=t
            Log.i(TAG,"Swim time="+swimController?.getTime());sound?.let { Log.i(TAG,"Music playing=${it.isPlaying} at=${it.currentPosition}") }
        }
        val ageBox=if(opened<0f)-1f else t-opened
        toys(t,home,ageBox)
        val emerge=ease((ageBox-.63f)/2.58f)
        keyLight.pose(home)
        keyLight.components[TransformComponent::class.java]?.setEulerAngles(
            EulerAngles(-47f,baseYaw*57.29578f-32f,0f))
        if(ageBox<3.21f){
            val leap=sin(emerge*3.14159f)
            val location=home+offset(.085f*sin(t*1.25f)*emerge,-.22f+.267f*emerge+.22f*leap+.078f*sin(t*1.76f)*emerge,-.84f-(1.14f+.09f*cos(t*1.3f))*emerge+.23f*leap,baseYaw)
            val degree=baseYaw*57.29578f
            island.pose(location,max(.001f,(1.12f+.055f*sin(t*1.3f))*emerge+.29f*leap),degree+18f*sin(t*.9f)*emerge,15f*leap+6f*cos(t*1.76f)*emerge)
            snow.hide()
            sledTrail.forEach { it.hide() }
            cabinShadow.hide()
            pineShadow.hide()
            house.hide()
            deer.hide()
            tree.hide()
            sled.hide()
            plume.hide()
            players.forEachIndexed { i,g ->
                g.star.hide()
                if(!ready || opened>=0f)rings[i].hide()
                g.clearHand()
                g.sparks.forEach { it.hide() }
            }
            val pulse=ease((ageBox-.16f)/1.15f)
            nova.pose(home+offset(0f,0f,-.94f,baseYaw),.001f+.185f*sin(3.14159f*pulse),degree,90f*pulse)
            if(ageBox<0f)effect(6,t,0,110,home+offset(0f,0f,-.95f,baseYaw))
            else effect(0,ageBox,0,110,home+offset(0f,0f,-.91f,baseYaw))
            if(ageBox<0f){
                label(when{
                    !active->trackingHint
                    !ready->"①    面向礼盒，等光环亮满"
                    caught==2->"向两边拉开    ←      →"
                    caught==1->"另一只手也捏住金环"
                    else->"②    双手捏住金环，向外拉"
                })
                board.pose(eye+offset(0f,.60f,-1.47f),.94f,yaw*57.29578f)
            }else board.hide()
            return
        }
        val elapsed=round.elapsed(t)
        if(round.closed(t) && !ended) {
            ended=true
            players.forEachIndexed { i,g -> g.held=false;g.closed=false;round.drop(i) }
        }
        val swim=if(!round.started)t else elapsed
        // Gentle forward tide only. No behind-the-head target or room-wide orbit.
        val part=swim%15f
        val crest=if(!round.started || ended)0f else sin(PI.toFloat()*((part-10f)/5f).coerceIn(0f,1f))
        val whaleAge=t-routeTimes[StarTarget.WHALE.ordinal]
        val bounce=if(whaleAge<.94f)sin(PI.toFloat()*whaleAge/.94f) else 0f
        val chimeAge=t-routeTimes[StarTarget.BELL.ordinal]
        val chime=if(chimeAge<1.42f)sin(PI.toFloat()*chimeAge/1.42f) else 0f
        swimController?.setSpeed(.98f+.28f*crest+.43f*bounce)
        val angle=baseYaw
        val radius=1.98f+.09f*cos(swim*1.3f)+.085f*crest
        val finish=if(finalAt<0f)0f else ease((t-finalAt)/1.8f)
        val x=.085f*sin(swim*1.25f)*(1-finish)
        val y=.047f+.048f*sin(swim*1.76f)+.117f*crest-.145f*finish+.094f*bounce
        val body=home+offset(x,y,-radius,angle)
        target=body+offset(-.072f,-.089f,.36f,angle)
        val scale=1.12f+.055f*sin(swim*1.3f)+.067f*finish+.072f*bounce
        island.pose(body,scale,angle*57.29578f+14f*sin(swim*.9f),4f*cos(swim*1.76f)-8f*bounce)
        snow.pose(Vector3.ZERO,max(.001f,growth(1,t)))
        // Follow the snow bank slope y = .044 - .285*x, just above its crest.
        pineShadow.pose(Vector3(-.055f,.067f,0f),max(.001f,.085f*growth(1,t)),0f,-15.9f)
        cabinShadow.pose(Vector3(-.214f,.112f,.01f),max(.001f,.095f*growth(2,t)),0f,-15.9f)
        tree.pose(Vector3(-.055f,.058f,0f),max(.001f,.372f*growth(1,t)))
        house.pose(Vector3(-.214f,.097f,.015f),max(.001f,.21f*growth(2,t)),20f)
        deer.pose(Vector3(.125f,.007f+.008f*abs(sin(4*t)),0f),max(.001f,.19f*growth(1,t)),12f)
        winterLights(t,body,angle)

        signals(t,home,ageBox)
        if(way.advance(t) { event,which,reward->award(event,which,reward,t) }) {
            finalAt=t
            best=max(best,score)
            context.getSharedPreferences("whale",0).edit().putInt("best",best).apply()
            Log.i(TAG,"Round over feeds=$feeds score=$score pairs=${round.pairs}")
        }
        input(0,players[0],data?.leftPinch,data?.left,t)
        input(1,players[1],data?.rightPinch,data?.right,t)
        val twinAge=t-effectAt
        val pulse=if(twinAge in 0f..1.6f)sin(PI.toFloat()*twinAge/1.6f) else 0f
        if(feeds>0)fairyLights.forEachIndexed { j,light ->
            val u=j/28f
            val r=.42f*(1-u)+.05f
            val size=2.95f+.77f*sin(t*4f-18*u)+pulse*3f+finish+chime*(1.9f+1.7f*sin(6*t-20*u))
            light.pose(Vector3(r*cos(25*u),.12f+.8f*u,r*sin(25*u)),size)
        }
        if(crownAt>=0f){
            val rise=ease((t-crownAt)/1.15f)
            val crown=body+offset(-.08f,.66f+.046f*sin(t*3f),.1f,angle)
            val heart=home+offset(0f,.38f,-1.67f,baseYaw)
            val pos=Vector3.lerp(Vector3.lerp(target,crown,rise),heart,finish)
            polaris.pose(pos,.001f+rise*(.19f+.017f*sin(t*4)+.077f*finish),angle*57.29578f,360f*rise+9f*sin(t*2f))
        }
        val holder=players.firstOrNull{it.held}
        if(holder!=null){
            players.forEachIndexed { hand,g ->
                if(g.held){
                    val end=anchors[g.route.ordinal]
                    for(j in 1..16) {
                        val u=j/17f
                        val path=Vector3.lerp(g.last,end,u)+Vector3.UP*(.165f*sin(PI.toFloat()*u))
                        dots[hand*32+j-1].pose(path,(.52f+.54f*u)*(1+.34f*sin(24*u-t*9)))
                        val q=j*TAU/16+t*1.28f
                        val r=if(g.route==StarTarget.WHALE).131f else .184f
                        dots[hand*32+j+15].pose(end+offset(r*cos(q),r*sin(q),.118f,baseYaw),1.46f)
                    }
                }
            }
        } else if(!ended && feeds==0 && !players.any{it.flying}){
            val u=(ageBox-3.21f)%3.05f
            val lift=ease((u-1.1f)/1.04f)
            val approach=1-ease(u/.85f)+ease((u-2.52f)/.51f)
            val s=eye+offset(.089f,-.085f,-.53f)
            val dest=s+offset(.071f*approach-.046f*lift,.147f*lift-.05f*approach,.023f)
            teach[1].pose(dest,.8f*(1-ease((u-2.3f)/.66f))+.001f,yaw*57.29578f)
            for(i in 0..13)dots[i].pose(s+offset(-.046f*i/13,.147f*i/13,.015f),.35f+.28f*sin(i*.45f-5*t))
        }
        var again=0f
        if(round.finished && t-finalAt>=1.8f) {
            // Either hand can restart. A fresh open -> sustained pinch is required.
            for(i in 0..1) {
                val pose=if(i==0)data?.left else data?.right
                val value=pinch[i]?.takeIf { pose!=null && Vector3.distance(it.pinchPose.position,eye)<1.35f }?.pinchValue
                again=max(again,replay[i].progress(t,value))
            }
            if(again>=1f) {
                sound?.release()
                sound=null
                restart()
                return
            }
            if(again>0f)for(i in 0..31) {
                val q=TAU*i/32
                dots[i].pose(eye+offset(.065f*sin(q),-.04f+.065f*cos(q),-.65f),if(i<again*32)1.2f else .34f)
            }
        }
        val hint=when {
            round.finished && round.crowned && t-finalAt<1.8f -> "北辰星冠   ·   五件礼物全点亮"
            round.finished && t-finalAt<1.8f -> "点亮 ${min(5,feeds)} / 5   ·   投喂 $feeds   ·   双星 ${round.pairs} 次"
            ended && !round.finished -> "最后一颗星还在路上"
            !active -> trackingHint
            round.finished -> if(again>0f)"保持捏合，等光环亮满" else "张开任一只手，再捏住 1 秒重玩"
            t<noticeUntil -> feedback
            players.all{it.held} -> "左手 ${routeNames[players[0].route.ordinal]}    右手 ${routeNames[players[1].route.ordinal]}  ·  一起松手"
            holder!=null -> aimRoute(holder)
            t-bridgeAt<2.6f -> "三路全亮   ·   极光星桥 +300"
            t-hit<1.23f -> text
            feeds==0 && !players.any{it.flying} -> "捏住星星   ·   左抛列车，直抛星鲸，右抛金铃"
            way.routes.visited==2 -> "再点亮一个新目标，架起星桥"
            !way.routes.finale -> "左右移手切换光路，抬手松开"
            feeds in 1..4 -> "下一份礼物  ·  "+gifts[feeds+1]
            feeds>=5 && !round.crowned -> "神投或双星  ·  点亮星冠 ${round.fragments}/3"
            else -> "列车连投提速  ·  双星敲铃加分"
        }
        val stats=when {
            round.finished -> "本局 $score    最佳 $best    星路 ${way.routes.visited}/3"
            !round.started -> "星讯三路    ·    抓星开启 45 秒挑战"
            else -> "第 ${round.wave(t)} 波    ${ceil(max(0f,ROUND-elapsed)).toInt()} 秒     $score 分    星路 ${way.routes.visited}/3"
        }
        label(hint,stats,min(feeds,5))
        board.pose(eye+offset(0f,.635f,-1.47f),.96f,yaw*57.29578f)
        val bank=6f*cos(swim*1.76f)
        val heading=angle+.314f*sin(swim*.9f)
        plume.pose(body+offset(.478f*scale,(.033f+.0084f*bank)*scale,-.218f*scale,heading),.32f+.11f*bounce,heading*57.29578f+9f*sin(t),bank+6f*sin(t*2))
        val age=t-hit
        if(combo>0 && age in 0f.. .62f && t-bridgeAt>2.6f) {
            nova.pose(burst,.001f+.154f*sin(PI.toFloat()*age/.62f),angle*57.29578f,49f*age)
        } else nova.hide()
        routeFx(t,home,finish)
    }
    fun dispose() {
        sound?.release()
        runCatching { hands.stop() }
        chimes?.release();chimes=null
        head.stop()
        roots.forEach { runCatching { it.destroy(true) } }
        roots.clear()
        badgeTextures.forEach{it.close()};badgeTextures.clear()
        boardTexture?.close()
        boardTexture=null
    }
}
