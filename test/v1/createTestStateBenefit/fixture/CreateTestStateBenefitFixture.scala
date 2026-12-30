/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createTestStateBenefit.fixture

import play.api.libs.json.{JsValue, Json}
import v1.createTestStateBenefit.model.request.CreateTestStateBenefitRequestBody
import v1.createTestStateBenefit.model.response.CreateTestStateBenefitResponse

object CreateTestStateBenefitFixture {

  val requestBodyModel: CreateTestStateBenefitRequestBody = CreateTestStateBenefitRequestBody(
    benefitType = "incapacityBenefit",
    startDate = "2026-08-03",
    endDate = Some("2026-12-05"),
    amount = Some(1999.99),
    taxPaid = Some(1999.99)
  )

  val mtdRequestBodyJson: JsValue = Json.parse(
    """
      |{
      |  "benefitType": "incapacityBenefit",
      |  "startDate": "2026-08-03",
      |  "endDate": "2026-12-05",
      |  "amount": 1999.99,
      |  "taxPaid": 1999.99
      |}
    """.stripMargin
  )

  val responseModel: CreateTestStateBenefitResponse = CreateTestStateBenefitResponse(benefitId = "a1e8057e-fbbc-47a8-a8b4-78d9f015c253")

  val downstreamResponseJson: JsValue = Json.parse(
    """
      |{
      |  "benefitId": "a1e8057e-fbbc-47a8-a8b4-78d9f015c253"
      |}
    """.stripMargin
  )

  val mtdResponseJson: JsValue = downstreamResponseJson

}
