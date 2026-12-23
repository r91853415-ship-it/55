package dev.sonicexe.client;

import dev.sonicexe.SonicExeMod;
import dev.sonicexe.entity.Anim;
import dev.sonicexe.entity.SonicExeEntity;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Xenophanes (Sonic.exe, "бог"): тёмно-синий ёж с длинными конечностями, ~95 частей, кристаллы на кончиках игл/ушей/бровей,
 * шрам-X на груди, белые перчатки с кровью, красные кроссовки. Анимации процедурные (см. Anim), переход между позами 6 тиков.
 */
public class SonicExeModel extends EntityModel<SonicExeEntity> {
    public static final EntityModelLayer LAYER = new EntityModelLayer(new Identifier(SonicExeMod.MOD_ID, "sonic_exe"), "main");

    private static final float PI = (float) Math.PI;
    private static final float DEG = PI / 180f;

    private final ModelPart root,
            all,
            hips,
            spine,
            chest,
            neck,
            head,
            muzzle,
            nose,
            fangL,
            fangR,
            jaw,
            lowTeeth,
            cheekL,
            cheekR,
            earL,
            earLt,
            earR,
            earRt,
            browL,
            browR,
            eyeL,
            eyeR,
            lidL,
            lidR,
            tuft,
            qb0,
            qt0,
            qc0,
            qb1,
            qt1,
            qc1,
            qb2,
            qt2,
            qc2,
            qb3,
            qt3,
            qc3,
            qb4,
            qt4,
            qc4,
            qb5,
            qt5,
            qc5,
            qb6,
            qt6,
            qc6,
            bs0,
            bs1,
            bs2,
            crysL,
            crysL2,
            crysR,
            crysR2,
            tail0,
            tail1,
            tail2,
            tailTip,
            armL,
            foreL,
            cuffL,
            elbL,
            handL,
            fL0,
            cL0,
            fL1,
            cL1,
            fL2,
            cL2,
            thL,
            tcL,
            armR,
            foreR,
            cuffR,
            elbR,
            handR,
            fR0,
            cR0,
            fR1,
            cR1,
            fR2,
            cR2,
            thR,
            tcR,
            legL,
            kneeL,
            shinL,
            strapL,
            footL,
            toeL,
            legR,
            kneeR,
            shinR,
            strapR,
            footR,
            toeR;

    private final List<ModelPart> posable = new ArrayList<>();
    private final ModelPart[] fL = new ModelPart[3], fR = new ModelPart[3], cL = new ModelPart[3], cR = new ModelPart[3];
    private final ModelPart[] qb = new ModelPart[7], qt = new ModelPart[7];
    private final ModelPart[] bsp = new ModelPart[3];
    private float[] snap;
    private float faceAngry, faceLid, faceJaw, faceRaise;

    public SonicExeModel(ModelPart root) {
        this.root = root;
        all = root.getChild("all");
        posable.add(all);
        hips = all.getChild("hips");
        posable.add(hips);
        spine = all.getChild("spine");
        posable.add(spine);
        chest = spine.getChild("chest");
        posable.add(chest);
        neck = chest.getChild("neck");
        posable.add(neck);
        head = neck.getChild("head");
        posable.add(head);
        muzzle = head.getChild("muzzle");
        posable.add(muzzle);
        nose = muzzle.getChild("nose");
        posable.add(nose);
        fangL = muzzle.getChild("fangL");
        posable.add(fangL);
        fangR = muzzle.getChild("fangR");
        posable.add(fangR);
        jaw = head.getChild("jaw");
        posable.add(jaw);
        lowTeeth = jaw.getChild("lowTeeth");
        posable.add(lowTeeth);
        cheekL = head.getChild("cheekL");
        posable.add(cheekL);
        cheekR = head.getChild("cheekR");
        posable.add(cheekR);
        earL = head.getChild("earL");
        posable.add(earL);
        earLt = earL.getChild("earLt");
        posable.add(earLt);
        earR = head.getChild("earR");
        posable.add(earR);
        earRt = earR.getChild("earRt");
        posable.add(earRt);
        browL = head.getChild("browL");
        posable.add(browL);
        browR = head.getChild("browR");
        posable.add(browR);
        eyeL = head.getChild("eyeL");
        posable.add(eyeL);
        eyeR = head.getChild("eyeR");
        posable.add(eyeR);
        lidL = head.getChild("lidL");
        posable.add(lidL);
        lidR = head.getChild("lidR");
        posable.add(lidR);
        tuft = head.getChild("tuft");
        posable.add(tuft);
        qb0 = head.getChild("qb0");
        posable.add(qb0);
        qt0 = qb0.getChild("qt0");
        posable.add(qt0);
        qc0 = qt0.getChild("qc0");
        posable.add(qc0);
        qb1 = head.getChild("qb1");
        posable.add(qb1);
        qt1 = qb1.getChild("qt1");
        posable.add(qt1);
        qc1 = qt1.getChild("qc1");
        posable.add(qc1);
        qb2 = head.getChild("qb2");
        posable.add(qb2);
        qt2 = qb2.getChild("qt2");
        posable.add(qt2);
        qc2 = qt2.getChild("qc2");
        posable.add(qc2);
        qb3 = head.getChild("qb3");
        posable.add(qb3);
        qt3 = qb3.getChild("qt3");
        posable.add(qt3);
        qc3 = qt3.getChild("qc3");
        posable.add(qc3);
        qb4 = head.getChild("qb4");
        posable.add(qb4);
        qt4 = qb4.getChild("qt4");
        posable.add(qt4);
        qc4 = qt4.getChild("qc4");
        posable.add(qc4);
        qb5 = head.getChild("qb5");
        posable.add(qb5);
        qt5 = qb5.getChild("qt5");
        posable.add(qt5);
        qc5 = qt5.getChild("qc5");
        posable.add(qc5);
        qb6 = head.getChild("qb6");
        posable.add(qb6);
        qt6 = qb6.getChild("qt6");
        posable.add(qt6);
        qc6 = qt6.getChild("qc6");
        posable.add(qc6);
        bs0 = chest.getChild("bs0");
        posable.add(bs0);
        bs1 = chest.getChild("bs1");
        posable.add(bs1);
        bs2 = chest.getChild("bs2");
        posable.add(bs2);
        crysL = chest.getChild("crysL");
        posable.add(crysL);
        crysL2 = chest.getChild("crysL2");
        posable.add(crysL2);
        crysR = chest.getChild("crysR");
        posable.add(crysR);
        crysR2 = chest.getChild("crysR2");
        posable.add(crysR2);
        tail0 = all.getChild("tail0");
        posable.add(tail0);
        tail1 = tail0.getChild("tail1");
        posable.add(tail1);
        tail2 = tail1.getChild("tail2");
        posable.add(tail2);
        tailTip = tail2.getChild("tailTip");
        posable.add(tailTip);
        armL = chest.getChild("armL");
        posable.add(armL);
        foreL = armL.getChild("foreL");
        posable.add(foreL);
        cuffL = foreL.getChild("cuffL");
        posable.add(cuffL);
        elbL = foreL.getChild("elbL");
        posable.add(elbL);
        handL = foreL.getChild("handL");
        posable.add(handL);
        fL0 = handL.getChild("fL0");
        posable.add(fL0);
        cL0 = fL0.getChild("cL0");
        posable.add(cL0);
        fL1 = handL.getChild("fL1");
        posable.add(fL1);
        cL1 = fL1.getChild("cL1");
        posable.add(cL1);
        fL2 = handL.getChild("fL2");
        posable.add(fL2);
        cL2 = fL2.getChild("cL2");
        posable.add(cL2);
        thL = handL.getChild("thL");
        posable.add(thL);
        tcL = thL.getChild("tcL");
        posable.add(tcL);
        armR = chest.getChild("armR");
        posable.add(armR);
        foreR = armR.getChild("foreR");
        posable.add(foreR);
        cuffR = foreR.getChild("cuffR");
        posable.add(cuffR);
        elbR = foreR.getChild("elbR");
        posable.add(elbR);
        handR = foreR.getChild("handR");
        posable.add(handR);
        fR0 = handR.getChild("fR0");
        posable.add(fR0);
        cR0 = fR0.getChild("cR0");
        posable.add(cR0);
        fR1 = handR.getChild("fR1");
        posable.add(fR1);
        cR1 = fR1.getChild("cR1");
        posable.add(cR1);
        fR2 = handR.getChild("fR2");
        posable.add(fR2);
        cR2 = fR2.getChild("cR2");
        posable.add(cR2);
        thR = handR.getChild("thR");
        posable.add(thR);
        tcR = thR.getChild("tcR");
        posable.add(tcR);
        legL = all.getChild("legL");
        posable.add(legL);
        kneeL = legL.getChild("kneeL");
        posable.add(kneeL);
        shinL = legL.getChild("shinL");
        posable.add(shinL);
        strapL = shinL.getChild("strapL");
        posable.add(strapL);
        footL = shinL.getChild("footL");
        posable.add(footL);
        toeL = footL.getChild("toeL");
        posable.add(toeL);
        legR = all.getChild("legR");
        posable.add(legR);
        kneeR = legR.getChild("kneeR");
        posable.add(kneeR);
        shinR = legR.getChild("shinR");
        posable.add(shinR);
        strapR = shinR.getChild("strapR");
        posable.add(strapR);
        footR = shinR.getChild("footR");
        posable.add(footR);
        toeR = footR.getChild("toeR");
        posable.add(toeR);
        for (int i = 0; i < 3; i++) {
            fL[i] = handL.getChild("fL" + i); fR[i] = handR.getChild("fR" + i);
            cL[i] = fL[i].getChild("cL" + i); cR[i] = fR[i].getChild("cR" + i);
        }
        qb[0] = qb0; qb[1] = qb1; qb[2] = qb2; qb[3] = qb3; qb[4] = qb4; qb[5] = qb5; qb[6] = qb6;
        qt[0] = qt0; qt[1] = qt1; qt[2] = qt2; qt[3] = qt3; qt[4] = qt4; qt[5] = qt5; qt[6] = qt6;
        bsp[0] = bs0; bsp[1] = bs1; bsp[2] = bs2;
        snap = new float[posable.size() * 6];
    }

    private static ModelPartData part(ModelPartData parent, String name, int u, int v,
                                      float x, float y, float z, float w, float h, float d,
                                      float px, float py, float pz, float rx, float ry, float rz) {
        return parent.addChild(name,
                ModelPartBuilder.create().uv(u, v).cuboid(x, y, z, w, h, d),
                ModelTransform.of(px, py, pz, rx, ry, rz));
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData md = new ModelData();
        ModelPartData r = md.getRoot();
        ModelPartData p_all = r.addChild("all", ModelPartBuilder.create(), ModelTransform.pivot(0f, 11f, 0f));
        ModelPartData p_hips = part(p_all, "hips", 200, 17, -3f, -1f, -2f, 6f, 3f, 4f, 0f, 0f, 0f, 0f, 0f, 0f);
        ModelPartData p_spine = part(p_all, "spine", 220, 17, -3f, -3f, -2f, 6f, 3f, 4f, 0f, -1f, 0f, 0f, 0f, 0f);
        ModelPartData p_chest = part(p_spine, "chest", 192, 0, -3.5f, -5f, -2.5f, 7f, 5f, 5f, 0f, -3f, 0f, 0f, 0f, 0f);
        ModelPartData p_neck = part(p_chest, "neck", 104, 33, -1.5f, -1f, -1.5f, 3f, 1f, 3f, 0f, -5f, 0f, 0f, 0f, 0f);
        ModelPartData p_head = part(p_neck, "head", 0, 0, -5f, -8f, -4.5f, 10f, 8f, 9f, 0f, -1f, 0f, 0f, 0f, 0f);
        ModelPartData p_muzzle = part(p_head, "muzzle", 0, 26, -2.5f, 0f, -4f, 5f, 3f, 4f, 0f, -3f, -4.5f, 0f, 0f, 0f);
        ModelPartData p_nose = part(p_muzzle, "nose", 216, 33, -1f, -1f, -0.5f, 2f, 2f, 1f, 0f, 0.2f, -4f, 0f, 0f, 0f);
        ModelPartData p_fangL = part(p_muzzle, "fangL", 222, 33, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 1.8f, 3f, -3f, 0f, 0f, 0f);
        ModelPartData p_fangR = part(p_muzzle, "fangR", 226, 33, -0.5f, 0f, -0.5f, 1f, 2f, 1f, -1.8f, 3f, -3f, 0f, 0f, 0f);
        ModelPartData p_jaw = part(p_head, "jaw", 86, 26, -2.5f, 0f, -5f, 5f, 1f, 5f, 0f, -0.5f, -3f, 0f, 0f, 0f);
        ModelPartData p_lowTeeth = part(p_jaw, "lowTeeth", 44, 38, -2f, -1f, -0.5f, 4f, 1f, 1f, 0f, 0f, -4.2f, 0f, 0f, 0f);
        ModelPartData p_cheekL = part(p_head, "cheekL", 116, 33, -1f, -1f, -2f, 2f, 2f, 2f, 5f, -2.5f, -1f, 0f, -0.5f, 0f);
        ModelPartData p_cheekR = part(p_head, "cheekR", 124, 33, -1f, -1f, -2f, 2f, 2f, 2f, -5f, -2.5f, -1f, 0f, 0.5f, 0f);
        ModelPartData p_earL = part(p_head, "earL", 118, 26, -1.5f, -3f, -1f, 3f, 3f, 2f, 3.4f, -8f, 0.5f, 0f, 0f, 0.35f);
        ModelPartData p_earLt = part(p_earL, "earLt", 132, 33, -1f, -3f, -0.5f, 2f, 3f, 1f, 0f, -3f, 0f, 0f, 0f, 0.1f);
        ModelPartData p_earR = part(p_head, "earR", 128, 26, -1.5f, -3f, -1f, 3f, 3f, 2f, -3.4f, -8f, 0.5f, 0f, 0f, -0.35f);
        ModelPartData p_earRt = part(p_earR, "earRt", 138, 33, -1f, -3f, -0.5f, 2f, 3f, 1f, 0f, -3f, 0f, 0f, 0f, -0.1f);
        ModelPartData p_browL = part(p_head, "browL", 54, 38, -2f, -0.5f, -0.5f, 4f, 1f, 1f, 2.7f, -7.3f, -4.7f, 0f, 0f, -0.25f);
        ModelPartData p_browR = part(p_head, "browR", 64, 38, -2f, -0.5f, -0.5f, 4f, 1f, 1f, -2.7f, -7.3f, -4.7f, 0f, 0f, 0.25f);
        ModelPartData p_eyeL = part(p_head, "eyeL", 138, 26, -2f, -2f, -0.5f, 4f, 4f, 1f, 2.7f, -4.6f, -4.5f, 0f, 0f, 0f);
        ModelPartData p_eyeR = part(p_head, "eyeR", 148, 26, -2f, -2f, -0.5f, 4f, 4f, 1f, -2.7f, -4.6f, -4.5f, 0f, 0f, 0f);
        ModelPartData p_lidL = part(p_head, "lidL", 158, 26, -2.5f, -2f, -0.5f, 5f, 4f, 1f, 2.7f, -4.6f, -3.4f, 0f, 0f, 0f);
        ModelPartData p_lidR = part(p_head, "lidR", 170, 26, -2.5f, -2f, -0.5f, 5f, 4f, 1f, -2.7f, -4.6f, -3.4f, 0f, 0f, 0f);
        ModelPartData p_tuft = part(p_head, "tuft", 182, 26, -1f, -1f, -3f, 2f, 2f, 3f, 0f, -8f, -2.5f, -0.6f, 0f, 0f);
        ModelPartData p_qb0 = part(p_head, "qb0", 38, 0, -2f, -2f, 0f, 4f, 4f, 7f, 0f, -7f, 3.2f, 0.55f, 0f, 0f);
        ModelPartData p_qt0 = part(p_qb0, "qt0", 216, 0, -1.5f, -1.5f, 0f, 3f, 3f, 6f, 0f, 0f, 7f, 0.14f, 0f, 0f);
        ModelPartData p_qc0 = part(p_qt0, "qc0", 192, 26, -1f, -1f, 0f, 2f, 2f, 3f, 0f, 0f, 6f, 0.1f, 0f, 0f);
        ModelPartData p_qb1 = part(p_head, "qb1", 60, 0, -2f, -2f, 0f, 4f, 4f, 7f, -2.8f, -5.8f, 3.4f, 0.3f, -0.3f, 0f);
        ModelPartData p_qt1 = part(p_qb1, "qt1", 234, 0, -1.5f, -1.5f, 0f, 3f, 3f, 6f, 0f, 0f, 7f, 0.14f, 0f, 0f);
        ModelPartData p_qc1 = part(p_qt1, "qc1", 202, 26, -1f, -1f, 0f, 2f, 2f, 3f, 0f, 0f, 6f, 0.1f, 0f, 0f);
        ModelPartData p_qb2 = part(p_head, "qb2", 82, 0, -2f, -2f, 0f, 4f, 4f, 7f, 2.8f, -5.8f, 3.4f, 0.3f, 0.3f, 0f);
        ModelPartData p_qt2 = part(p_qb2, "qt2", 0, 17, -1.5f, -1.5f, 0f, 3f, 3f, 6f, 0f, 0f, 7f, 0.14f, 0f, 0f);
        ModelPartData p_qc2 = part(p_qt2, "qc2", 212, 26, -1f, -1f, 0f, 2f, 2f, 3f, 0f, 0f, 6f, 0.1f, 0f, 0f);
        ModelPartData p_qb3 = part(p_head, "qb3", 104, 0, -2f, -2f, 0f, 4f, 4f, 7f, -3.3f, -3.6f, 3.6f, -0.05f, -0.42f, 0f);
        ModelPartData p_qt3 = part(p_qb3, "qt3", 18, 17, -1.5f, -1.5f, 0f, 3f, 3f, 6f, 0f, 0f, 7f, 0.14f, 0f, 0f);
        ModelPartData p_qc3 = part(p_qt3, "qc3", 222, 26, -1f, -1f, 0f, 2f, 2f, 3f, 0f, 0f, 6f, 0.1f, 0f, 0f);
        ModelPartData p_qb4 = part(p_head, "qb4", 126, 0, -2f, -2f, 0f, 4f, 4f, 7f, 3.3f, -3.6f, 3.6f, -0.05f, 0.42f, 0f);
        ModelPartData p_qt4 = part(p_qb4, "qt4", 36, 17, -1.5f, -1.5f, 0f, 3f, 3f, 6f, 0f, 0f, 7f, 0.14f, 0f, 0f);
        ModelPartData p_qc4 = part(p_qt4, "qc4", 232, 26, -1f, -1f, 0f, 2f, 2f, 3f, 0f, 0f, 6f, 0.1f, 0f, 0f);
        ModelPartData p_qb5 = part(p_head, "qb5", 148, 0, -2f, -2f, 0f, 4f, 4f, 7f, -2.6f, -1.5f, 3.6f, -0.42f, -0.28f, 0f);
        ModelPartData p_qt5 = part(p_qb5, "qt5", 54, 17, -1.5f, -1.5f, 0f, 3f, 3f, 6f, 0f, 0f, 7f, 0.14f, 0f, 0f);
        ModelPartData p_qc5 = part(p_qt5, "qc5", 242, 26, -1f, -1f, 0f, 2f, 2f, 3f, 0f, 0f, 6f, 0.1f, 0f, 0f);
        ModelPartData p_qb6 = part(p_head, "qb6", 170, 0, -2f, -2f, 0f, 4f, 4f, 7f, 2.6f, -1.5f, 3.6f, -0.42f, 0.28f, 0f);
        ModelPartData p_qt6 = part(p_qb6, "qt6", 72, 17, -1.5f, -1.5f, 0f, 3f, 3f, 6f, 0f, 0f, 7f, 0.14f, 0f, 0f);
        ModelPartData p_qc6 = part(p_qt6, "qc6", 0, 33, -1f, -1f, 0f, 2f, 2f, 3f, 0f, 0f, 6f, 0.1f, 0f, 0f);
        ModelPartData p_bs0 = part(p_chest, "bs0", 90, 17, -1.5f, -1.5f, 0f, 3f, 3f, 6f, 0f, -3.8f, 2.4f, 0.8f, 0f, 0f);
        ModelPartData p_bs1 = part(p_chest, "bs1", 108, 17, -1.5f, -1.5f, 0f, 3f, 3f, 6f, -1.8f, -1.4f, 2.4f, 0.45f, -0.25f, 0f);
        ModelPartData p_bs2 = part(p_chest, "bs2", 126, 17, -1.5f, -1.5f, 0f, 3f, 3f, 6f, 1.8f, -1.4f, 2.4f, 0.45f, 0.25f, 0f);
        ModelPartData p_crysL = part(p_chest, "crysL", 18, 26, -1f, -5f, -1f, 2f, 5f, 2f, 3.6f, -4.8f, 0.5f, 0f, 0f, 0.55f);
        ModelPartData p_crysL2 = part(p_chest, "crysL2", 10, 33, -1f, -3f, -1f, 2f, 3f, 2f, 4.6f, -3.2f, 1.5f, 0.2f, 0f, 0.95f);
        ModelPartData p_crysR = part(p_chest, "crysR", 26, 26, -1f, -5f, -1f, 2f, 5f, 2f, -3.6f, -4.8f, 0.5f, 0f, 0f, -0.55f);
        ModelPartData p_crysR2 = part(p_chest, "crysR2", 18, 33, -1f, -3f, -1f, 2f, 3f, 2f, -4.6f, -3.2f, 1.5f, 0.2f, 0f, -0.95f);
        ModelPartData p_tail0 = part(p_all, "tail0", 106, 26, -1.5f, -1.5f, 0f, 3f, 3f, 3f, 0f, -0.5f, 2f, 0.5f, 0f, 0f);
        ModelPartData p_tail1 = part(p_tail0, "tail1", 26, 33, -1f, -1f, 0f, 2f, 2f, 3f, 0f, 0f, 3f, 0.2f, 0f, 0f);
        ModelPartData p_tail2 = part(p_tail1, "tail2", 144, 33, -1f, -1f, 0f, 2f, 2f, 2f, 0f, 0f, 3f, 0.2f, 0f, 0f);
        ModelPartData p_tailTip = part(p_tail2, "tailTip", 230, 33, -0.5f, -0.5f, 0f, 1f, 1f, 2f, 0f, 0f, 2f, 0.1f, 0f, 0f);
        ModelPartData p_armL = part(p_chest, "armL", 168, 17, -1f, 0f, -1f, 2f, 6f, 2f, 4.5f, -4f, 0f, 0f, 0f, -0.42f);
        ModelPartData p_foreL = part(p_armL, "foreL", 176, 17, -1f, 0f, -1f, 2f, 6f, 2f, 0f, 6f, 0f, -0.35f, 0f, 0f);
        ModelPartData p_cuffL = part(p_foreL, "cuffL", 152, 33, -1.5f, 0f, -1.5f, 3f, 1f, 3f, 0f, 5f, 0f, 0f, 0f, 0f);
        ModelPartData p_elbL = part(p_foreL, "elbL", 164, 33, -0.5f, -0.5f, 0f, 1f, 1f, 3f, 0f, 0.5f, 1f, 0.35f, 0f, 0f);
        ModelPartData p_handL = part(p_foreL, "handL", 36, 33, -1.5f, 0f, -1.5f, 3f, 2f, 3f, 0f, 6f, 0f, -0.2f, 0f, 0f);
        ModelPartData p_fL0 = part(p_handL, "fL0", 236, 33, -0.5f, 0f, -0.5f, 1f, 2f, 1f, -1f, 2f, -1f, 0f, 0f, -0.12f);
        ModelPartData p_cL0 = part(p_fL0, "cL0", 240, 33, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, 0f, -0.25f, 0f, 0f);
        ModelPartData p_fL1 = part(p_handL, "fL1", 244, 33, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, -1f, 0f, 0f, 0f);
        ModelPartData p_cL1 = part(p_fL1, "cL1", 248, 33, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, 0f, -0.25f, 0f, 0f);
        ModelPartData p_fL2 = part(p_handL, "fL2", 252, 33, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 1f, 2f, -1f, 0f, 0f, 0.12f);
        ModelPartData p_cL2 = part(p_fL2, "cL2", 0, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, 0f, -0.25f, 0f, 0f);
        ModelPartData p_thL = part(p_handL, "thL", 4, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, -1.7f, 0.4f, -0.5f, 0f, 0f, -0.7f);
        ModelPartData p_tcL = part(p_thL, "tcL", 8, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, 0f, -0.2f, 0f, 0f);
        ModelPartData p_armR = part(p_chest, "armR", 184, 17, -1f, 0f, -1f, 2f, 6f, 2f, -4.5f, -4f, 0f, 0f, 0f, 0.42f);
        ModelPartData p_foreR = part(p_armR, "foreR", 192, 17, -1f, 0f, -1f, 2f, 6f, 2f, 0f, 6f, 0f, -0.35f, 0f, 0f);
        ModelPartData p_cuffR = part(p_foreR, "cuffR", 172, 33, -1.5f, 0f, -1.5f, 3f, 1f, 3f, 0f, 5f, 0f, 0f, 0f, 0f);
        ModelPartData p_elbR = part(p_foreR, "elbR", 184, 33, -0.5f, -0.5f, 0f, 1f, 1f, 3f, 0f, 0.5f, 1f, 0.35f, 0f, 0f);
        ModelPartData p_handR = part(p_foreR, "handR", 48, 33, -1.5f, 0f, -1.5f, 3f, 2f, 3f, 0f, 6f, 0f, -0.2f, 0f, 0f);
        ModelPartData p_fR0 = part(p_handR, "fR0", 12, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, -1f, 2f, -1f, 0f, 0f, -0.12f);
        ModelPartData p_cR0 = part(p_fR0, "cR0", 16, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, 0f, -0.25f, 0f, 0f);
        ModelPartData p_fR1 = part(p_handR, "fR1", 20, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, -1f, 0f, 0f, 0f);
        ModelPartData p_cR1 = part(p_fR1, "cR1", 24, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, 0f, -0.25f, 0f, 0f);
        ModelPartData p_fR2 = part(p_handR, "fR2", 28, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 1f, 2f, -1f, 0f, 0f, 0.12f);
        ModelPartData p_cR2 = part(p_fR2, "cR2", 32, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, 0f, -0.25f, 0f, 0f);
        ModelPartData p_thR = part(p_handR, "thR", 36, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 1.7f, 0.4f, -0.5f, 0f, 0f, 0.7f);
        ModelPartData p_tcR = part(p_thR, "tcR", 40, 38, -0.5f, 0f, -0.5f, 1f, 2f, 1f, 0f, 2f, 0f, -0.2f, 0f, 0f);
        ModelPartData p_legL = part(p_all, "legL", 144, 17, -1.5f, 0f, -1.5f, 3f, 6f, 3f, 2.2f, 0f, 0f, 0f, 0f, 0f);
        ModelPartData p_kneeL = part(p_legL, "kneeL", 60, 33, -1f, -1f, -3f, 2f, 2f, 3f, 0f, 5.4f, -1.4f, 0.3f, 0f, 0f);
        ModelPartData p_shinL = part(p_legL, "shinL", 34, 26, -1f, 0f, -1f, 2f, 5f, 2f, 0f, 6f, 0f, 0f, 0f, 0f);
        ModelPartData p_strapL = part(p_shinL, "strapL", 70, 33, -1.5f, 0f, -1.5f, 3f, 2f, 3f, 0f, 3.2f, 0f, 0f, 0f, 0f);
        ModelPartData p_footL = part(p_shinL, "footL", 42, 26, -2f, 0f, -3.5f, 4f, 2f, 5f, 0f, 5f, 0.4f, 0f, 0f, 0f);
        ModelPartData p_toeL = part(p_footL, "toeL", 192, 33, -2f, -1f, -2f, 4f, 2f, 2f, 0f, 1f, -3.5f, 0f, 0f, 0f);
        ModelPartData p_legR = part(p_all, "legR", 156, 17, -1.5f, 0f, -1.5f, 3f, 6f, 3f, -2.2f, 0f, 0f, 0f, 0f, 0f);
        ModelPartData p_kneeR = part(p_legR, "kneeR", 82, 33, -1f, -1f, -3f, 2f, 2f, 3f, 0f, 5.4f, -1.4f, 0.3f, 0f, 0f);
        ModelPartData p_shinR = part(p_legR, "shinR", 60, 26, -1f, 0f, -1f, 2f, 5f, 2f, 0f, 6f, 0f, 0f, 0f, 0f);
        ModelPartData p_strapR = part(p_shinR, "strapR", 92, 33, -1.5f, 0f, -1.5f, 3f, 2f, 3f, 0f, 3.2f, 0f, 0f, 0f, 0f);
        ModelPartData p_footR = part(p_shinR, "footR", 68, 26, -2f, 0f, -3.5f, 4f, 2f, 5f, 0f, 5f, 0.4f, 0f, 0f, 0f);
        ModelPartData p_toeR = part(p_footR, "toeR", 204, 33, -2f, -1f, -2f, 4f, 2f, 2f, 0f, 1f, -3.5f, 0f, 0f, 0f);
        return TexturedModelData.of(md, 256, 256);
    }

    // =========================== ВСПОМОГАТЕЛЬНОЕ ===========================

    private static float sm(float x) { x = MathHelper.clamp(x, 0f, 1f); return x * x * (3f - 2f * x); }
    private static float lerp(float a, float b, float k) { return a + (b - a) * k; }

    private void snapshot() {
        int i = 0;
        for (ModelPart p : posable) {
            snap[i++] = p.pitch; snap[i++] = p.yaw; snap[i++] = p.roll;
            snap[i++] = p.pivotX; snap[i++] = p.pivotY; snap[i++] = p.pivotZ;
        }
    }

    /** k = 0 -> предыдущая поза (snap), k = 1 -> текущая. */
    private void blendFromSnap(float k) {
        int i = 0;
        for (ModelPart p : posable) {
            p.pitch = lerp(snap[i], p.pitch, k); p.yaw = lerp(snap[i + 1], p.yaw, k); p.roll = lerp(snap[i + 2], p.roll, k);
            p.pivotX = lerp(snap[i + 3], p.pivotX, k); p.pivotY = lerp(snap[i + 4], p.pivotY, k); p.pivotZ = lerp(snap[i + 5], p.pivotZ, k);
            i += 6;
        }
    }

    /** Симметрично: p -- наклон вперёд (отрицательный), out > 0 -- в стороны, fp -- сгиб локтя. */
    private void arms(float p, float out, float fp) {
        armL.pitch = p; armR.pitch = p; armL.roll = -out; armR.roll = out; foreL.pitch = fp; foreR.pitch = fp;
    }

    /** curl 0..1 -- сжать пальцы в кулак; отрицательный -- растопырить когти. */
    private void curl(boolean left, float c) {
        ModelPart[] f = left ? fL : fR, k = left ? cL : cR;
        for (int i = 0; i < 3; i++) {
            f[i].pitch = -c * 1.35f;
            k[i].pitch = -c * 0.9f - 0.15f;
            f[i].roll = (i - 1) * (c < 0 ? 0.35f * -c : 0.05f);
        }
        ModelPart th = left ? thL : thR, tc = left ? tcL : tcR;
        th.pitch = -c * 0.6f; tc.pitch = -c * 0.7f;
    }

    private void legs(float thL_, float shL_, float thR_, float shR_) {
        legL.pitch = thL_; shinL.pitch = shL_; footL.pitch = -(thL_ + shL_);
        legR.pitch = thR_; shinR.pitch = shR_; footR.pitch = -(thR_ + shR_);
    }

    private void quills(float add) { for (ModelPart q : qb) q.pitch += add; }

    // =========================== ПОЗЫ ===========================

    @Override
    public void setAngles(SonicExeEntity e, float limbAngle, float limbDistance, float t, float headYaw, float headPitch) {
        int anim = e.getAnim();
        float at = t - e.getAnimStartAge();
        float k = sm(at / 6f);
        if (k < 1f && e.getPrevAnim() != anim) {
            pose(e, e.getPrevAnim(), 99f, limbAngle, limbDistance, t, headYaw, headPitch);
            snapshot();
            pose(e, anim, at, limbAngle, limbDistance, t, headYaw, headPitch);
            blendFromSnap(k);
        } else {
            pose(e, anim, at, limbAngle, limbDistance, t, headYaw, headPitch);
        }
    }

    private void pose(SonicExeEntity e, int anim, float at, float limbAngle, float limbDistance, float t, float headYaw, float headPitch) {
        for (ModelPart p : posable) p.resetTransform();
        faceAngry = 0.4f; faceLid = 0f; faceJaw = 0.12f; faceRaise = 0f;
        boolean run = e.isSprinting();
        float amp = Math.min(1f, limbDistance * 1.5f);
        float swing = limbAngle * (run ? 0.85f : 0.6662f);
        float breathe = MathHelper.sin(t * 0.09f);

        // ---------- базовая поза (ходьба/бег/дыхание) ----------
        spine.pitch = 0.12f + breathe * 0.02f + amp * (run ? 0.55f : 0.18f);
        chest.pitch = 0.08f + breathe * 0.03f + amp * (run ? 0.2f : 0.05f);
        neck.pitch = 0.1f + amp * 0.1f;
        head.yaw = headYaw * DEG * 0.9f;
        head.pitch = headPitch * DEG - 0.12f - amp * (run ? 0.55f : 0.15f);
        spine.yaw = MathHelper.cos(swing) * 0.12f * amp;
        chest.yaw = -spine.yaw * 1.4f;
        all.pivotY += Math.abs(MathHelper.cos(swing)) * (run ? 1.4f : 0.7f) * amp;
        all.roll = MathHelper.sin(swing) * 0.04f * amp;
        float legAmp = (run ? 1.7f : 1.25f) * amp;
        legL.pitch = MathHelper.cos(swing) * legAmp;
        legR.pitch = MathHelper.cos(swing + PI) * legAmp;
        shinL.pitch = Math.max(0f, MathHelper.sin(swing)) * (run ? 2.1f : 1.6f) * amp;
        shinR.pitch = Math.max(0f, MathHelper.sin(swing + PI)) * (run ? 2.1f : 1.6f) * amp;
        footL.pitch = -(legL.pitch + shinL.pitch) * 0.55f; footR.pitch = -(legR.pitch + shinR.pitch) * 0.55f;
        toeL.pitch = Math.max(0f, -MathHelper.sin(swing)) * 0.6f * amp; toeR.pitch = Math.max(0f, -MathHelper.sin(swing + PI)) * 0.6f * amp;
        if (run) {   // бег Соника: руки отведены назад
            armL.pitch = 1.0f + MathHelper.cos(swing + PI) * 0.35f * amp; armR.pitch = 1.0f + MathHelper.cos(swing) * 0.35f * amp;
            armL.roll = -0.2f; armR.roll = 0.2f; foreL.pitch = -0.15f; foreR.pitch = -0.15f;
        } else {
            armL.pitch = MathHelper.cos(swing + PI) * 1.0f * amp + 0.05f + breathe * 0.03f;
            armR.pitch = MathHelper.cos(swing) * 1.0f * amp + 0.05f - breathe * 0.03f;
            armL.roll = -0.42f - breathe * 0.04f; armR.roll = 0.42f + breathe * 0.04f;
            foreL.pitch = -0.35f - amp * 0.8f; foreR.pitch = -0.35f - amp * 0.8f;
        }
        curl(true, 0.25f); curl(false, 0.25f);
        tail0.yaw = MathHelper.sin(t * 0.12f + swing) * 0.25f;
        tail1.yaw = MathHelper.sin(t * 0.12f + swing - 0.9f) * 0.32f;
        tail2.yaw = MathHelper.sin(t * 0.12f + swing - 1.8f) * 0.4f;
        tail0.pitch -= amp * (run ? 0.55f : 0.2f);
        for (int i = 0; i < 7; i++) {
            qb[i].pitch += MathHelper.sin(t * 0.12f + i * 1.3f) * 0.04f - amp * (run ? 0.35f : 0.1f);
            qb[i].yaw += MathHelper.sin(t * 0.1f + i * 2.1f) * 0.03f;
            qt[i].pitch += MathHelper.sin(t * 0.17f + i) * 0.05f;
        }
        for (int i = 0; i < 3; i++) bsp[i].pitch += MathHelper.sin(t * 0.14f + i) * 0.06f - amp * 0.2f;
        crysL.roll += MathHelper.sin(t * 0.11f) * 0.06f - amp * 0.1f; crysR.roll -= MathHelper.sin(t * 0.11f + 1f) * 0.06f - amp * 0.1f;
        crysL2.roll += MathHelper.sin(t * 0.13f) * 0.07f; crysR2.roll -= MathHelper.sin(t * 0.13f + 2f) * 0.07f;
        int phaseF = e.getPhase();          // чем выше фаза боя, тем злее лицо и шире кристаллы
        if (phaseF > 0) { quills(0.12f * phaseF); crysL.roll += 0.1f * phaseF; crysR.roll -= 0.1f * phaseF; faceAngry += 0.15f * phaseF; }
        float flick = (e.age + e.getId()) % 61 < 3 ? MathHelper.sin(t * 2.5f) * 0.45f : 0f;
        earL.roll += flick; earR.roll -= flick;
        earLt.roll += MathHelper.sin(t * 0.2f) * 0.08f - flick; earRt.roll -= MathHelper.sin(t * 0.2f + 1f) * 0.08f - flick;
        cheekL.yaw += MathHelper.sin(t * 0.15f) * 0.05f; cheekR.yaw -= MathHelper.sin(t * 0.15f) * 0.05f;
        if ((e.age + e.getId() * 7) % 83 < 3) {   // глитч-подёргивание
            head.roll += MathHelper.sin(t * 13f) * 0.3f; spine.yaw += MathHelper.sin(t * 17f) * 0.1f;
        }
        if (!e.isOnGround() && !e.isTouchingWater() && anim == Anim.NORMAL) {   // в воздухе
            arms(-0.9f, 0.75f, -0.4f); legs(-0.6f, 1.2f, 0.3f, 0.6f);
        }

        // ---------- особые состояния ----------
        switch (anim) {
            case Anim.CHARGE -> {
                all.pivotY += 4.4f; all.pivotX += MathHelper.sin(t * 2.6f) * 0.5f;
                legs(-1.1f, 1.8f, -1.1f, 1.8f);
                spine.pitch = 0.75f; chest.pitch = 0.3f; neck.pitch = -0.5f;
                head.pitch = headPitch * DEG - 0.1f;
                arms(1.3f, 0.3f, -0.3f); curl(true, 0.8f); curl(false, 0.8f);
                faceJaw = 0.5f + MathHelper.sin(t * 2f) * 0.1f; faceAngry = 1f;
                quills(0.3f); tail0.pitch -= 0.5f;
            }
            case Anim.DASH -> {
                all.pivotY += 3.6f; all.pitch = t * 1.7f;
                spine.pitch = 1.4f; chest.pitch = 1.0f; neck.pitch = 0.6f; head.pitch = 0.8f; head.yaw = 0f;
                legs(-1.9f, 2.4f, -1.9f, 2.4f);
                arms(-1.2f, 0.4f, -1.6f); curl(true, 1f); curl(false, 1f);
                faceJaw = 0.2f; faceAngry = 1f; quills(-0.45f); tail0.pitch += 0.6f;
            }
            case Anim.RAGE -> {
                float sh = MathHelper.sin(t * 2.3f);
                all.pivotX += sh * 0.6f; all.pivotZ += MathHelper.cos(t * 2.9f) * 0.4f;
                spine.pitch = -0.15f; chest.pitch = -0.35f; head.pitch = headPitch * DEG - 0.6f;
                faceJaw = 1.0f + MathHelper.sin(t * 1.7f) * 0.1f; faceAngry = 1.2f;
                arms(-0.4f, 1.25f + sh * 0.08f, -0.9f); curl(true, -0.6f); curl(false, -0.6f);
                legL.roll = -0.25f; legR.roll = 0.25f; legs(-0.1f, 0.2f, -0.1f, 0.2f);
                earL.pitch = 0.8f; earR.pitch = 0.8f; quills(0.55f);
                tail0.pitch -= 0.6f; tail0.yaw = MathHelper.sin(t * 0.9f) * 0.6f;
                crysL.roll += 0.3f; crysR.roll -= 0.3f;
            }
            case Anim.LAUGH -> {
                float sh = MathHelper.sin(t * 1.9f);
                spine.pitch = -0.2f + sh * 0.08f; chest.pitch = -0.1f + sh * 0.12f; head.pitch = -0.75f + sh * 0.12f;
                head.yaw = headYaw * DEG * 0.3f; head.roll = MathHelper.sin(t * 0.95f) * 0.15f;
                faceJaw = 0.9f + Math.abs(sh) * 0.25f; faceLid = 0.7f; faceAngry = -0.3f; faceRaise = 0.5f;
                arms(-0.7f, 0.15f, -1.5f); curl(true, 0.3f); curl(false, 0.3f);     // руки на животе
                legR.pitch = -Math.max(0f, MathHelper.sin(t * 0.95f)) * 0.5f;
                tail0.yaw = MathHelper.sin(t * 0.6f) * 0.5f;
            }
            case Anim.GLITCH -> {
                float j = MathHelper.sin(t * 37f);
                all.pivotX += j * 0.9f; all.pivotY += MathHelper.cos(t * 29f) * 0.5f;
                spine.yaw += MathHelper.sin(t * 41f) * 0.35f; head.roll += MathHelper.sin(t * 53f) * 0.5f; head.yaw += MathHelper.cos(t * 47f) * 0.4f;
                armL.roll = -0.9f * Math.abs(j) - 0.2f; armR.roll = 0.9f * Math.abs(j) + 0.2f;
                faceJaw = 0.6f + Math.abs(j) * 0.4f; faceAngry = j;
            }
            case Anim.SCAN -> {
                float sw = MathHelper.sin(at * 0.085f);
                all.pivotY += 0.8f; spine.pitch = 0.2f; spine.yaw = sw * 0.35f; chest.yaw = sw * 0.2f;
                head.yaw = sw * 1.15f; head.pitch = -0.05f + MathHelper.sin(at * 0.17f) * 0.1f;
                armR.pitch = -2.0f; armR.roll = 0.25f; foreR.pitch = -1.9f; curl(false, -0.1f);   // ладонь над глазами
                armL.pitch = 0.1f; legs(-0.15f, 0.3f, 0.1f, 0.2f);
                earL.yaw += sw * 0.3f; earR.yaw += sw * 0.3f; faceAngry = 0.3f;
            }
            case Anim.LISTEN -> {
                float tw = MathHelper.sin(t * 0.7f) * 0.03f;
                head.roll = 0.38f + tw; head.pitch = 0.05f; head.yaw = headYaw * DEG * 0.4f;
                armR.pitch = -0.35f; armR.roll = 1.0f; foreR.pitch = -2.3f; curl(false, 0.35f);
                armL.pitch = 0.1f; spine.pitch = 0.1f; spine.roll = 0.06f;
                earR.pitch = -0.25f; earL.pitch = -0.25f; earR.yaw -= 0.4f; earL.yaw += 0.4f; faceAngry = 0f; faceJaw = 0.05f;
            }
            case Anim.SNIFF -> {
                float b = MathHelper.sin(t * 0.7f);
                spine.pitch = 0.7f; chest.pitch = 0.25f; neck.pitch = 0.35f + b * 0.05f; head.pitch = 0.3f + b * 0.12f;
                head.yaw = MathHelper.sin(t * 0.08f) * 0.4f; muzzle.pitch += b * 0.06f; nose.pitch += b * 0.1f;
                arms(-0.35f, 0.3f, -0.8f); curl(true, 0.4f); curl(false, 0.4f);
                legs(-0.3f, 0.5f, -0.1f, 0.3f); faceJaw = 0.15f + Math.abs(b) * 0.05f; faceAngry = 0f;
                tail0.pitch -= 0.2f;
            }
            case Anim.MINE -> {
                float s = MathHelper.sin(t * 1.1f);
                spine.pitch = 0.3f + Math.abs(s) * 0.1f; chest.yaw = s * 0.3f; spine.yaw = s * 0.15f;
                armR.pitch = -1.55f + s * 0.85f; armL.pitch = -1.55f - s * 0.85f; armR.roll = 0.12f; armL.roll = -0.12f;
                foreR.pitch = -0.25f - Math.max(0f, s) * 0.3f; foreL.pitch = -0.25f - Math.max(0f, -s) * 0.3f;
                curl(true, 1f); curl(false, 1f);
                legL.roll = -0.12f; legR.roll = 0.12f; legs(-0.35f, 0.5f, 0.25f, 0.45f); all.pivotY += 1f;
                faceAngry = 1f; faceJaw = 0.3f; quills(0.15f);
            }
            case Anim.BUILD -> {
                float p = (t * 0.45f) % 1f, sw = MathHelper.sin(p * PI);
                all.pivotY += 1.8f; legs(-0.45f, 0.9f, -0.1f, 0.4f); spine.pitch = 0.35f; head.pitch = 0.35f + headPitch * DEG * 0.3f;
                armR.pitch = -1.0f - sw * 0.7f; armR.roll = 0.2f; foreR.pitch = -0.5f - sw * 0.4f;
                armL.pitch = -1.1f; armL.roll = -0.15f; foreL.pitch = -1.3f; curl(true, 0.6f); curl(false, 0.3f);
                faceAngry = 0.2f; faceJaw = 0.1f;
            }
            case Anim.PILLAR -> {
                spine.pitch = 0.45f; head.pitch = 0.7f; neck.pitch = 0.3f;
                legs(-0.75f, 1.3f, -0.55f, 1.1f);
                armL.pitch = -0.5f; armR.pitch = -0.5f; armL.roll = -0.2f; armR.roll = 0.2f; foreL.pitch = -0.7f; foreR.pitch = -0.7f;
                curl(true, 0.5f); curl(false, 0.5f); faceAngry = 0.6f;
            }
            case Anim.STALK -> {
                all.pivotY += 5.6f; spine.pitch = 0.9f; chest.pitch = 0.3f; neck.pitch = -0.55f;
                head.pitch = headPitch * DEG - 0.15f;
                float c = MathHelper.cos(swing) * 0.65f * Math.max(amp, 0.25f);
                legs(-1.0f + c, 1.8f, -1.0f - c, 1.8f);
                armL.pitch = -0.6f - c * 0.9f; armR.pitch = -0.6f + c * 0.9f; armL.roll = -0.3f; armR.roll = 0.3f;
                foreL.pitch = -0.7f; foreR.pitch = -0.7f; curl(true, -0.5f); curl(false, -0.5f);
                tail0.pitch -= 0.45f; earL.pitch = -0.3f; earR.pitch = -0.3f; faceJaw = 0.2f; faceAngry = 0.8f;
            }
            case Anim.AMBUSH -> {
                spine.pitch = 0f; chest.pitch = 0f; neck.pitch = 0f; head.roll = 0.24f; head.pitch = headPitch * DEG;
                arms(0.0f, 0.1f, -0.05f); curl(true, -0.4f); curl(false, -0.4f);
                legs(0f, 0f, 0f, 0f); faceJaw = 0.35f; faceAngry = 0.1f; tail0.yaw = 0f; tail1.yaw = 0f; tail2.yaw = 0f;
                if ((e.age + e.getId()) % 90 < 2) head.roll = -0.3f;
            }
            case Anim.POINT -> {
                float w = MathHelper.sin(t * 0.45f) * 0.12f;
                armR.pitch = -1.55f + w; armR.roll = 0.05f; foreR.pitch = 0f; curl(false, 0.9f);
                fR[1].pitch = 0f; cR[1].pitch = 0f;
                armL.roll = -0.75f; foreL.pitch = -0.2f; curl(true, 0.2f);
                head.roll = 0.15f; faceJaw = 0.25f; faceAngry = -0.2f; spine.pitch = 0.05f;
            }
            case Anim.DANCE -> {
                float s = MathHelper.sin(t * 0.3f), s2 = MathHelper.sin(t * 0.6f);
                all.pivotX += s * 1.2f; all.pivotY += Math.abs(s2) * 0.8f; all.yaw = MathHelper.sin(t * 0.15f) * 0.5f;
                spine.roll = -s * 0.15f; spine.pitch = 0.1f;
                legs(s * 0.5f - 0.2f, 0.7f, -s * 0.5f - 0.2f, 0.7f);
                armL.pitch = -0.8f + s2 * 0.8f; armR.pitch = -0.8f - s2 * 0.8f; armL.roll = -0.5f; armR.roll = 0.5f;
                foreL.pitch = -1.2f; foreR.pitch = -1.2f; head.pitch = s2 * 0.12f; head.roll = s * 0.2f;
                tail0.yaw = MathHelper.sin(t * 0.7f) * 0.6f; faceJaw = 0.3f; faceAngry = -0.3f; faceRaise = 0.4f;
            }
            case Anim.WAVE -> {
                armR.pitch = -0.2f; armR.roll = 2.5f; foreR.pitch = 0f; foreR.roll = MathHelper.sin(t * 0.55f) * 0.65f;
                curl(false, -0.5f); head.roll = 0.2f + MathHelper.sin(t * 0.05f) * 0.1f;
                faceJaw = 0.3f; faceAngry = -0.4f; faceRaise = 0.6f; spine.pitch = 0.05f; armL.roll = -0.3f;
            }
            case Anim.CLAP -> {
                float c = MathHelper.sin(t * 0.35f); c = Math.max(0f, c); c = c * c;
                float roll = lerp(0.55f, -0.15f, c);
                armL.pitch = -0.8f; armR.pitch = -0.8f; armL.roll = roll - 0.0f; armR.roll = -roll;
                armL.roll = -roll; armR.roll = roll;
                foreL.pitch = -1.15f; foreR.pitch = -1.15f; head.pitch = 0.05f + c * 0.1f; spine.pitch = -0.05f;
                faceJaw = 0.2f; faceAngry = -0.3f; faceLid = 0.2f;
            }
            case Anim.EMERGE -> {
                float p = sm(at / 30f);
                all.pivotY += (1f - p) * 5.5f; spine.pitch = lerp(1.1f, 0.12f, p); chest.pitch = lerp(0.5f, 0.05f, p);
                head.pitch = lerp(0.9f, headPitch * DEG - 0.1f, p); neck.pitch = lerp(0.6f, 0.1f, p);
                legs(lerp(-1.0f, 0f, p), lerp(1.7f, 0.1f, p), lerp(-1.0f, 0f, p), lerp(1.7f, 0.1f, p));
                arms(lerp(-0.3f, 0.05f, p), lerp(0.1f, 0.5f + (p > 0.8f ? 0.3f : 0f), p), -0.4f);
                if (p < 0.7f) { all.pivotX += MathHelper.sin(t * 31f) * 0.5f * (1f - p); head.roll += MathHelper.sin(t * 43f) * 0.3f; }
                faceJaw = 0.4f * (1f - p) + 0.1f; faceAngry = 0.8f;
            }
            case Anim.CONFUSED -> {
                head.yaw = MathHelper.sin(t * 0.07f) * 0.7f; head.roll = 0.22f; head.pitch = 0.1f;
                armR.pitch = -2.6f; armR.roll = 0.35f; foreR.pitch = -2.0f + MathHelper.sin(t * 0.9f) * 0.15f; curl(false, 0.4f);
                armL.pitch = -0.2f; armL.roll = -0.7f; foreL.pitch = -1.0f; curl(true, -0.4f);
                earL.pitch = 0.2f; earR.roll += 0.4f; faceAngry = -0.5f; faceRaise = 0.8f; faceJaw = 0.1f;
                spine.pitch = 0.05f;
            }
            case Anim.SIT -> {
                float b = MathHelper.sin(t * 0.06f);
                all.pivotY += 10.2f; legL.pitch = -1.5f; legR.pitch = -1.5f; legL.roll = 0.55f; legR.roll = -0.55f;
                shinL.pitch = 2.7f; shinR.pitch = 2.7f; footL.pitch = -1.2f; footR.pitch = -1.2f;
                spine.pitch = 0.2f + b * 0.02f; chest.pitch = 0.15f; head.yaw = MathHelper.sin(t * 0.03f) * 0.8f; head.pitch = 0.1f + b * 0.04f;
                arms(-0.65f, 0.3f, -0.7f); curl(true, 0.2f); curl(false, 0.2f);
                tail0.pitch += 0.3f; faceAngry = 0f; faceLid = 0.35f;
            }
            case Anim.SWIM -> {
                all.pitch = 1.25f; all.pivotY -= 2f; head.pitch = -0.95f; neck.pitch = -0.4f; spine.pitch = 0f; chest.pitch = 0f;
                float s = MathHelper.sin(t * 0.5f);
                legs(s * 0.5f, 0.3f + Math.max(0f, -s) * 0.6f, -s * 0.5f, 0.3f + Math.max(0f, s) * 0.6f);
                armL.pitch = t * 0.33f; armR.pitch = t * 0.33f + PI; armL.roll = -0.15f; armR.roll = 0.15f; foreL.pitch = -0.1f; foreR.pitch = -0.1f;
                faceJaw = 0.05f;
            }
            case Anim.ROLL -> {
                all.pitch = at * 0.52f; all.pivotY += 3.6f; legs(-1.7f, 2.3f, -1.7f, 2.3f); arms(-1.3f, 0.2f, -1.6f);
                curl(true, 1f); curl(false, 1f); head.pitch = 0.9f; spine.pitch = 1.2f;
            }
            case Anim.ROAR -> {
                float p = sm(at / 8f), sh = MathHelper.sin(t * 2.7f) * 0.05f * p;
                head.pitch = -0.95f * p; spine.pitch = lerp(0.12f, -0.15f, p); chest.pitch = -0.4f * p; faceJaw = 1.05f * p; faceAngry = 1f;
                arms(-0.2f * p, 0.9f * p, -0.6f * p); curl(true, -0.7f * p); curl(false, -0.7f * p);
                spine.roll = sh; quills(0.4f * p); earL.pitch = 0.6f * p; earR.pitch = 0.6f * p; tail0.pitch -= 0.4f * p;
            }
            case Anim.TRACK -> {
                all.pivotY += 8.0f; legR.pitch = 0.1f; shinR.pitch = 1.7f; footR.pitch = -1.5f; legL.pitch = -1.5f; shinL.pitch = 1.4f; footL.pitch = 0f;
                spine.pitch = 0.95f; chest.pitch = 0.3f; head.pitch = 0.7f + MathHelper.sin(t * 0.6f) * 0.06f; neck.pitch = 0.3f;
                armR.pitch = -0.75f; armR.roll = 0.15f; foreR.pitch = -0.25f; armL.pitch = -0.2f; armL.roll = -0.4f; foreL.pitch = -0.5f;
                float cr = MathHelper.sin(t * 0.4f) * 0.4f + 0.4f; curl(false, cr); curl(true, 0.2f);
                faceAngry = 0.2f; faceJaw = 0.1f;
            }
            case Anim.SLAM -> {          // удар с неба: взлёт (руки вверх) -> пике (кулаки вниз) -> приседание после удара
                float sVy = (float) e.getVelocity().y;
                if (e.isOnGround()) {
                    all.pivotY += 5.0f; legs(-1.2f, 1.9f, -1.2f, 1.9f); spine.pitch = 0.8f; chest.pitch = 0.4f; head.pitch = 0.2f;
                    arms(0.2f, 0.9f, -0.2f); curl(true, 1f); curl(false, 1f); faceJaw = 0.4f; faceAngry = 1f;
                } else if (sVy > 0.15f) {
                    spine.pitch = -0.2f; chest.pitch = -0.2f; head.pitch = -0.3f; arms(-2.9f, 0.3f, -0.4f); curl(true, 1f); curl(false, 1f);
                    legs(-0.9f, 1.4f, -0.6f, 1.2f); faceJaw = 0.6f; faceAngry = 1f; quills(0.3f);
                } else if (sVy < -0.2f) {
                    spine.pitch = 0.9f; chest.pitch = 0.5f; neck.pitch = 0.4f; head.pitch = 0.5f; arms(-0.3f, 0.2f, -0.2f); curl(true, 1f); curl(false, 1f);
                    legs(-0.4f, 0.5f, -0.4f, 0.5f); quills(-0.5f); faceJaw = 0.9f; faceAngry = 1f;
                } else {
                    spine.pitch = -0.35f; arms(-3.0f, 0.2f, -0.3f); curl(true, 1f); curl(false, 1f); legs(-0.7f, 1.2f, -0.5f, 1.0f); faceAngry = 1f; faceJaw = 0.5f;
                }
            }
            case Anim.ERUPT -> {         // воздеть руки, собрать кристаллы, ударить по земле
                float eP = sm((at - 16f) / 4f);
                armL.pitch = lerp(-2.6f, -0.2f, eP); armR.pitch = armL.pitch;
                armL.roll = lerp(-0.5f, -0.25f, eP); armR.roll = -armL.roll;
                foreL.pitch = lerp(-0.4f, -0.1f, eP); foreR.pitch = foreL.pitch;
                curl(true, lerp(-0.6f, 1f, eP)); curl(false, lerp(-0.6f, 1f, eP));
                spine.pitch = lerp(-0.25f, 0.95f, eP); chest.pitch = lerp(-0.2f, 0.4f, eP); head.pitch = lerp(-0.4f, 0.5f, eP);
                all.pivotY += 2.5f * eP; legs(lerp(-0.2f, -0.9f, eP), lerp(0.3f, 1.3f, eP), lerp(0.1f, -0.5f, eP), lerp(0.3f, 0.9f, eP));
                faceJaw = 0.5f; faceAngry = 1f; quills(lerp(0.4f, -0.2f, eP));
                crysL.roll += 0.3f * (1f - eP); crysR.roll -= 0.3f * (1f - eP);
            }
            case Anim.CHAOS -> {         // парит, раскинув руки; перед ударом руки резко вперёд
                float cSn = sm((at - 25f) / 3f);
                all.pivotY -= (2.2f + MathHelper.sin(t * 0.15f) * 0.6f) * (1f - cSn); all.pivotX += MathHelper.sin(t * 6f) * 0.15f;
                legs(0.1f, 0.3f, 0.2f, 0.2f); spine.pitch = lerp(-0.1f, 0.3f, cSn); chest.pitch = -0.1f; head.pitch = lerp(-0.6f, 0.1f, cSn);
                arms(lerp(-2.6f, -1.5f, cSn), lerp(0.9f, 0.1f, cSn), -0.3f);
                curl(true, lerp(-0.8f, 1f, cSn)); curl(false, lerp(-0.8f, 1f, cSn));
                faceRaise = 1f; faceAngry = -0.2f; faceJaw = 0.2f; quills(0.6f * (1f - cSn));
                crysL.roll += 0.4f; crysR.roll -= 0.4f; tail0.pitch -= 0.4f;
            }
            case Anim.GRAB -> {          // правая рука тянется вперёд, потом сжимается и тянет на себя
                float gP = sm((at - 14f) / 6f);
                armR.pitch = -1.5f; armR.roll = 0.1f; foreR.pitch = lerp(-0.05f, -1.2f, gP); curl(false, lerp(-0.8f, 1f, gP));
                armL.pitch = lerp(0.3f, 0f, gP); armL.roll = -0.7f; curl(true, 0.4f);
                spine.pitch = lerp(0.3f, -0.35f, gP); chest.pitch = lerp(0.1f, -0.2f, gP);
                head.pitch = headPitch * DEG - 0.2f; head.yaw = headYaw * DEG * 0.8f;
                legs(-0.5f, 0.7f, 0.5f, 0.5f); legL.roll = -0.2f; legR.roll = 0.2f; faceJaw = 0.4f; faceAngry = 1f;
            }
            case Anim.SCREAM -> {        // голова назад, челюсть вниз -> выброс вперёд
                float rel = sm((at - 20f) / 3f);
                head.pitch = lerp(-1.0f, 0.15f, rel); neck.pitch = lerp(-0.4f, 0.2f, rel);
                spine.pitch = lerp(-0.3f, 0.4f, rel); chest.pitch = lerp(-0.4f, 0.2f, rel);
                faceJaw = lerp(1.1f, 1.3f, rel); faceAngry = 1.2f; arms(0.15f, 0.35f, -0.5f); curl(true, 1f); curl(false, 1f);
                all.pivotX += MathHelper.sin(t * 8f) * 0.25f * (1f - rel); quills(0.5f); earL.pitch = 0.9f; earR.pitch = 0.9f;
            }
            case Anim.HOMING -> {        // шар в воздухе, руки вперёд
                all.pivotY += 3.6f; all.pitch = t * 1.9f;
                spine.pitch = 1.3f; chest.pitch = 0.9f; neck.pitch = 0.5f; head.pitch = 0.7f; head.yaw = 0f;
                legs(-1.8f, 2.3f, -1.8f, 2.3f); arms(-1.6f, 0.3f, -1.5f); curl(true, 1f); curl(false, 1f);
                faceJaw = 0.3f; faceAngry = 1f; quills(-0.4f); tail0.pitch += 0.5f;
            }
            case Anim.METEOR -> {        // подъём, раскинутые руки в зените, пике головой вниз
                float mVy = (float) e.getVelocity().y;
                if (mVy > 0.1f) {
                    arms(-2.8f, 0.4f, -0.4f); curl(true, 1f); curl(false, 1f); legs(-0.8f, 1.3f, -0.6f, 1.1f); spine.pitch = -0.1f; faceAngry = 1f; faceJaw = 0.5f;
                } else if (mVy < -0.3f) {
                    spine.pitch = 1.3f; chest.pitch = 0.6f; head.pitch = 0.8f; arms(-2.9f, 0.05f, -0.05f); curl(true, 1f); curl(false, 1f);
                    legs(0.7f, 0.2f, 0.7f, 0.2f); quills(-0.6f); tail0.pitch += 0.8f; faceAngry = 1.2f; faceJaw = 0.9f;
                } else {
                    all.pivotX += MathHelper.sin(t * 5f) * 0.2f; arms(-2.9f, 1.1f, -0.5f); curl(true, -0.7f); curl(false, -0.7f);
                    head.pitch = -0.8f; spine.pitch = -0.3f; chest.pitch = -0.3f; legs(0.1f, 0.4f, 0.2f, 0.3f); quills(0.6f); faceJaw = 0.8f; faceAngry = 1f;
                }
            }
            case Anim.POWERUP -> {       // присел, сжал кулаки -> взрыв силы
                float pC = sm(at / 12f) * (1f - sm((at - 26f) / 4f)), pB = sm((at - 26f) / 4f);
                all.pivotY += 3.2f * pC; legs(-1.0f * pC, 1.6f * pC, -1.0f * pC, 1.6f * pC);
                spine.pitch = lerp(lerp(0.12f, 0.8f, pC), -0.3f, pB);
                arms(lerp(1.0f * pC, -2.2f, pB), lerp(0.3f, 1.2f, pB), -0.3f);
                curl(true, lerp(1f, -0.8f, pB)); curl(false, lerp(1f, -0.8f, pB));
                head.pitch = lerp(headPitch * DEG, -1.0f, pB); faceJaw = lerp(0.3f, 1.1f, pB); faceAngry = 1.2f;
                quills(0.7f * pB + 0.3f * pC); crysL.roll += 0.5f * pB; crysR.roll -= 0.5f * pB; all.pivotX += MathHelper.sin(t * 3f) * 0.4f * pB;
            }
            case Anim.LEAP -> {
                spine.pitch = 0.5f; chest.pitch = 0.2f; head.pitch = headPitch * DEG;
                arms(-2.7f, 0.25f, -0.2f); curl(true, -0.6f); curl(false, -0.6f);
                legs(0.6f, 0.8f, 0.8f, 0.6f); faceJaw = 0.95f; faceAngry = 1f; tail0.pitch -= 0.3f; quills(-0.4f);
            }
            default -> { }
        }

        // ---------- удары (поверх обычной позы / хождения) ----------
        int ak = e.getAtkKind();
        if (ak > 0 && (anim == Anim.NORMAL || anim == Anim.STALK)) {
            float q = (t - e.getAtkStartAge()) / 12f;
            if (q >= 0f && q <= 1f) {
                float s = q < 0.4f ? -q / 0.4f : q < 0.7f ? lerp(-1f, 1f, (q - 0.4f) / 0.3f) : 1f - (q - 0.7f) / 0.3f;
                float p = (s + 1f) / 2f;     // 0 -- замах, 1 -- удар
                switch (ak) {
                    case Anim.ATK_SLASH_R -> {
                        armR.pitch = lerp(0.2f, -1.7f, p); armR.roll = lerp(1.5f, -0.35f, p); foreR.pitch = lerp(-0.2f, -0.6f, p);
                        spine.yaw = lerp(0.6f, -0.7f, p); curl(false, -0.7f); faceJaw = 0.5f * p;
                    }
                    case Anim.ATK_SLASH_L -> {
                        armL.pitch = lerp(0.2f, -1.7f, p); armL.roll = lerp(-1.5f, 0.35f, p); foreL.pitch = lerp(-0.2f, -0.6f, p);
                        spine.yaw = lerp(-0.6f, 0.7f, p); curl(true, -0.7f); faceJaw = 0.5f * p;
                    }
                    case Anim.ATK_CROSS -> {
                        armL.pitch = lerp(0.1f, -1.6f, p); armR.pitch = lerp(0.1f, -1.6f, p);
                        armL.roll = lerp(-1.4f, 0.5f, p); armR.roll = lerp(1.4f, -0.5f, p); curl(true, -0.8f); curl(false, -0.8f);
                        spine.pitch += 0.3f * p; faceJaw = 0.7f * p;
                    }
                    case Anim.ATK_SMASH -> {
                        arms(lerp(-3.0f, -1.1f, p), 0.15f, lerp(-0.3f, -0.1f, p)); curl(true, 1f); curl(false, 1f);
                        spine.pitch = lerp(-0.3f, 0.9f, p); chest.pitch += 0.3f * p; head.pitch += 0.4f * p; all.pivotY += 2f * p;
                        legs(lerp(0.3f, -0.8f, p), lerp(0.4f, 1.0f, p), 0.2f, 0.4f);
                    }
                    case Anim.ATK_KICK -> {
                        legR.pitch = lerp(0.8f, -1.9f, p); shinR.pitch = lerp(1.4f, 0.1f, p); footR.pitch = lerp(-0.4f, -0.2f, p);
                        spine.pitch = lerp(0.2f, -0.3f, p); arms(lerp(0.4f, -0.3f, p), 0.9f, -0.5f);
                    }
                    case Anim.ATK_BITE -> {
                        spine.pitch += 0.6f * p; neck.pitch += 0.4f * p; head.pitch += 0.3f * p;
                        faceJaw = s < 0f ? 1.0f : 1.0f * (1f - p) * 1.0f; arms(-1.4f * p, 0.5f, -0.4f);
                        curl(true, -0.6f); curl(false, -0.6f);
                    }
                    default -> { }
                }
            }
        }

        // ---------- вздрагивание от урона ----------
        if (e.hurtTime > 0 && anim != Anim.DASH && anim != Anim.GLITCH) {
            float h = e.hurtTime / 10f;
            spine.pitch -= 0.3f * h; head.pitch -= 0.4f * h; head.roll += 0.2f * h; faceLid = Math.max(faceLid, 0.9f * h); faceJaw += 0.3f * h;
            armL.roll -= 0.3f * h; armR.roll += 0.3f * h;
        }

        // ---------- лицо ----------
        jaw.pitch = faceJaw + MathHelper.sin(t * 0.35f) * 0.02f;
        float blink = ((e.age + e.getId() * 13) % 110) < 4 ? 1f : 0f;
        float lid = Math.max(faceLid, anim == Anim.AMBUSH ? 0f : blink);
        lidL.pivotZ = -3.4f - 1.9f * lid; lidR.pivotZ = -3.4f - 1.9f * lid;
        browL.roll = -0.25f * faceAngry; browR.roll = 0.25f * faceAngry;
        browL.pivotY = -7.3f - faceRaise; browR.pivotY = -7.3f - faceRaise;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, float red, float green, float blue, float alpha) {
        root.render(matrices, vertices, light, overlay, red, green, blue, alpha);
    }
}
