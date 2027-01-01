/*
 * This file is part of MinecraftAuth - https://github.com/RaphiMC/MinecraftAuth
 * Copyright (C) 2022-2027 RK_01/RaphiMC and contributors
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package net.raphimc.minecraftauth.xbl.request;

import com.google.gson.JsonObject;
import net.lenni0451.commons.gson.elements.GsonObject;
import net.lenni0451.commons.httpclient.HttpResponse;
import net.raphimc.minecraftauth.msa.model.MsaApplicationConfig;
import net.raphimc.minecraftauth.msa.model.MsaToken;
import net.raphimc.minecraftauth.util.http.content.JsonContent;
import net.raphimc.minecraftauth.xbl.model.XblDeviceToken;
import net.raphimc.minecraftauth.xbl.model.XblSisuTokens;
import net.raphimc.minecraftauth.xbl.model.XblTitleToken;
import net.raphimc.minecraftauth.xbl.model.XblUserToken;
import net.raphimc.minecraftauth.xbl.model.XblXstsToken;
import net.raphimc.minecraftauth.xbl.responsehandler.XblResponseHandler;

import java.net.MalformedURLException;
import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;

public class XblSisuAuthorizeRequest extends SignedXblPostRequest implements XblResponseHandler<XblSisuTokens> {

    public XblSisuAuthorizeRequest(final MsaApplicationConfig applicationConfig, final MsaToken token, final XblDeviceToken deviceToken, final KeyPair ecdsa256KeyPair, final String relyingParty) throws MalformedURLException {
        super("https://sisu.xboxlive.com/authorize");
        if (!applicationConfig.isTitleClientId()) {
            throw new IllegalArgumentException("Client id must be a title client id for XBL SISU authentication");
        }

        final JsonObject postData = new JsonObject();
        postData.addProperty("Sandbox", "RETAIL");
        postData.addProperty("UseModernGamertag", true);
        postData.addProperty("AppId", applicationConfig.getClientId());
        postData.addProperty("AccessToken", "t=" + token.getAccessToken());
        postData.addProperty("DeviceToken", deviceToken.getToken());
        postData.add("ProofKey", this.getProofKey((ECPublicKey) ecdsa256KeyPair.getPublic()));
        postData.addProperty("RelyingParty", relyingParty);

        this.setContent(new JsonContent(postData));
        this.appendSignatureHeader((ECPrivateKey) ecdsa256KeyPair.getPrivate());
    }

    @Override
    public XblSisuTokens handle(final HttpResponse response, final GsonObject json) {
        return new XblSisuTokens(
            XblUserToken.fromApiJson(json.reqObject("UserToken")),
            XblTitleToken.fromApiJson(json.reqObject("TitleToken")),
            XblXstsToken.fromApiJson(json.reqObject("AuthorizationToken"))
        );
    }

}
